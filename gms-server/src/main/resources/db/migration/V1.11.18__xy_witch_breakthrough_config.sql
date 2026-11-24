-- ============================================================
-- 2026-11-21 魔女森林 / 突破石配置 DB 化（可运维：Web 管理 + reload 热更 + 时段轮换）。
-- 三张表：奖项表 xy_witch_reward / 档位表 xy_breakthrough_tier / 全局配置单行 xy_witch_activity_config。
-- Manager.reload() 全量读表 → 按当前时间过滤生效时段 → 不可变快照原子替换。
-- 严格 DB 语义：表空即无奖励/不可用（不回退代码默认）。种子仅初始化一次（WHERE NOT EXISTS）。
-- 时段格式 'HH:mm'，effective_from/to 为 NULL 表示全天；跨午夜（from>to）按次日处理。
-- 时区：服务端本地时区 Asia/Shanghai。
-- ============================================================

-- ---- 奖项表：两条奖池（50 普通 / 100 高级），每条带权重/评级/生效时段 ----
CREATE TABLE IF NOT EXISTS `xy_witch_reward` (
  `id` BIGINT(20) NOT NULL AUTO_INCREMENT COMMENT '自增主键 ID',
  `pool_type` INT(11) NOT NULL DEFAULT '0' COMMENT '奖池：0=普通50池，1=高级100池',
  `item_id` INT(11) NOT NULL COMMENT '奖励道具 ID',
  `qty` INT(11) NOT NULL DEFAULT '1' COMMENT '数量',
  `weight` INT(11) NOT NULL DEFAULT '100' COMMENT '随机权重（越大越常见）',
  `grade` INT(11) NOT NULL DEFAULT '0' COMMENT '评级 0..4，对应 WZ Grade；4=特殊奖励触发 EffectSS',
  `effective_from` TIME DEFAULT NULL COMMENT '每日生效起始 HH:mm，NULL=全天',
  `effective_to` TIME DEFAULT NULL COMMENT '每日生效结束 HH:mm，NULL=全天；from>to 表示跨午夜',
  `enabled` TINYINT(1) NOT NULL DEFAULT '1' COMMENT '是否启用：0=不参与抽奖',
  `sort_order` INT(11) NOT NULL DEFAULT '0' COMMENT '排序',
  `remark` VARCHAR(255) DEFAULT NULL COMMENT '备注',
  `create_time` DATETIME DEFAULT NULL,
  `update_time` DATETIME DEFAULT NULL,
  PRIMARY KEY (`id`),
  KEY `idx_witch_reward_pool` (`pool_type`, `enabled`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='魔女森林奖池配置：奖项/权重/评级/生效时段';

-- 种子：普通池（与升级前硬编码一致），高级池（含 grade4 极稀有）
INSERT INTO `xy_witch_reward`
  (`pool_type`,`item_id`,`qty`,`weight`,`grade`,`effective_from`,`effective_to`,`enabled`,`sort_order`,`remark`,`create_time`,`update_time`)
SELECT 0,2000000,5,400,0,NULL,NULL,1,1,'红药水x5',NOW(),NOW() FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `xy_witch_reward` WHERE pool_type=0);
INSERT INTO `xy_witch_reward`
  (`pool_type`,`item_id`,`qty`,`weight`,`grade`,`effective_from`,`effective_to`,`enabled`,`sort_order`,`remark`,`create_time`,`update_time`)
SELECT 0,2000002,5,300,0,NULL,NULL,1,2,'橙药水x5',NOW(),NOW() FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `xy_witch_reward` WHERE pool_type=0 AND item_id=2000002);
INSERT INTO `xy_witch_reward`
  (`pool_type`,`item_id`,`qty`,`weight`,`grade`,`effective_from`,`effective_to`,`enabled`,`sort_order`,`remark`,`create_time`,`update_time`)
SELECT 0,2040002,1,80,1,NULL,NULL,1,3,'祝福卷x1',NOW(),NOW() FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `xy_witch_reward` WHERE pool_type=0 AND item_id=2040002);
INSERT INTO `xy_witch_reward`
  (`pool_type`,`item_id`,`qty`,`weight`,`grade`,`effective_from`,`effective_to`,`enabled`,`sort_order`,`remark`,`create_time`,`update_time`)
SELECT 0,4010000,1,20,2,NULL,NULL,1,4,'稀有宝石x1',NOW(),NOW() FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `xy_witch_reward` WHERE pool_type=0 AND item_id=4010000);
INSERT INTO `xy_witch_reward`
  (`pool_type`,`item_id`,`qty`,`weight`,`grade`,`effective_from`,`effective_to`,`enabled`,`sort_order`,`remark`,`create_time`,`update_time`)
SELECT 1,2000000,10,300,0,NULL,NULL,1,1,'红药水x10',NOW(),NOW() FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `xy_witch_reward` WHERE pool_type=1 AND item_id=2000000);
INSERT INTO `xy_witch_reward`
  (`pool_type`,`item_id`,`qty`,`weight`,`grade`,`effective_from`,`effective_to`,`enabled`,`sort_order`,`remark`,`create_time`,`update_time`)
SELECT 1,4010000,3,120,2,NULL,NULL,1,2,'稀有宝石x3',NOW(),NOW() FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `xy_witch_reward` WHERE pool_type=1 AND item_id=4010000);
INSERT INTO `xy_witch_reward`
  (`pool_type`,`item_id`,`qty`,`weight`,`grade`,`effective_from`,`effective_to`,`enabled`,`sort_order`,`remark`,`create_time`,`update_time`)
SELECT 1,4001000,1,80,3,NULL,NULL,1,3,'稀有掉落x1',NOW(),NOW() FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `xy_witch_reward` WHERE pool_type=1 AND item_id=4001000);
INSERT INTO `xy_witch_reward`
  (`pool_type`,`item_id`,`qty`,`weight`,`grade`,`effective_from`,`effective_to`,`enabled`,`sort_order`,`remark`,`create_time`,`update_time`)
SELECT 1,4030000,1,30,4,NULL,NULL,1,4,'极稀有x1（特殊奖励）',NOW(),NOW() FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `xy_witch_reward` WHERE pool_type=1 AND item_id=4030000);

-- ---- 档位表：突破石道具 / 成功率 / 增量 / 生效时段 ----
CREATE TABLE IF NOT EXISTS `xy_breakthrough_tier` (
  `id` BIGINT(20) NOT NULL AUTO_INCREMENT COMMENT '自增主键 ID',
  `item_id` INT(11) NOT NULL COMMENT '突破石道具 ID（唯一业务键）',
  `success_rate` INT(11) NOT NULL DEFAULT '100' COMMENT '成功率 0..100',
  `delta` BIGINT(20) NOT NULL DEFAULT '0' COMMENT '成功时破功值增量',
  `effective_from` TIME DEFAULT NULL COMMENT '每日生效起始 HH:mm，NULL=全天',
  `effective_to` TIME DEFAULT NULL COMMENT '每日生效结束 HH:mm，NULL=全天',
  `enabled` TINYINT(1) NOT NULL DEFAULT '1' COMMENT '是否启用',
  `sort_order` INT(11) NOT NULL DEFAULT '0' COMMENT '排序（客户端 itemId=0 时选第一个持有>0 的档位）',
  `remark` VARCHAR(255) DEFAULT NULL,
  `create_time` DATETIME DEFAULT NULL,
  `update_time` DATETIME DEFAULT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uq_breakthrough_tier_item` (`item_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='突破石档位配置：道具/成功率/增量/生效时段';

INSERT INTO `xy_breakthrough_tier`
  (`item_id`,`success_rate`,`delta`,`effective_from`,`effective_to`,`enabled`,`sort_order`,`remark`,`create_time`,`update_time`)
SELECT 2630800,30,500000,NULL,NULL,1,1,'100万突破石30%',NOW(),NOW() FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `xy_breakthrough_tier` WHERE item_id=2630800);
INSERT INTO `xy_breakthrough_tier`
  (`item_id`,`success_rate`,`delta`,`effective_from`,`effective_to`,`enabled`,`sort_order`,`remark`,`create_time`,`update_time`)
SELECT 2630801,100,500000,NULL,NULL,1,2,'50万突破石100%',NOW(),NOW() FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `xy_breakthrough_tier` WHERE item_id=2630801);
INSERT INTO `xy_breakthrough_tier`
  (`item_id`,`success_rate`,`delta`,`effective_from`,`effective_to`,`enabled`,`sort_order`,`remark`,`create_time`,`update_time`)
SELECT 2630802,100,1000000,NULL,NULL,1,3,'500万突破石100%',NOW(),NOW() FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `xy_breakthrough_tier` WHERE item_id=2630802);

-- ---- 全局配置单行：消耗 / 十连 / 奇迹时间 / 定时轮换周期 ----
CREATE TABLE IF NOT EXISTS `xy_witch_activity_config` (
  `id` BIGINT(20) NOT NULL AUTO_INCREMENT COMMENT '自增主键 ID',
  `cost_50` INT(11) NOT NULL DEFAULT '50' COMMENT '普通池单次点券消耗',
  `cost_100` INT(11) NOT NULL DEFAULT '100' COMMENT '高级池单次点券消耗',
  `ten_draw_count` INT(11) NOT NULL DEFAULT '10' COMMENT '十连抽次数',
  `miracle_from` TIME DEFAULT NULL COMMENT '奇迹时间窗口起始 HH:mm（layer:miracleTime 特效）',
  `miracle_to` TIME DEFAULT NULL COMMENT '奇迹时间窗口结束 HH:mm',
  `cycle_minutes` INT(11) NOT NULL DEFAULT '5' COMMENT '时段轮换 reload 周期（分钟）；TimerManager 定期 reload 用',
  `enabled` TINYINT(1) NOT NULL DEFAULT '1' COMMENT '是否启用该行：0=严格 DB 语义下视为无配置',
  `remark` VARCHAR(255) DEFAULT NULL,
  `create_time` DATETIME DEFAULT NULL,
  `update_time` DATETIME DEFAULT NULL,
  PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='魔女森林全局活动配置：单行控制消耗/十连/奇迹时间/轮换周期';

-- 默认行：与升级前硬编码一致。WHERE NOT EXISTS 兜底：运维删行后严格语义=活动不可用。
INSERT INTO `xy_witch_activity_config`
  (`cost_50`,`cost_100`,`ten_draw_count`,`miracle_from`,`miracle_to`,`cycle_minutes`,`enabled`,`remark`,`create_time`,`update_time`)
SELECT 50,100,10,'18:00:00','23:59:59',5,1,'默认：50/100点券、十连10次、奇迹时间18:00-23:59、5分钟轮换',NOW(),NOW()
FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `xy_witch_activity_config`);
