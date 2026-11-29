-- ============================================================
-- 2026-11-24 每日签到 / 每日礼物奖励 DB 化（Web 管理 + reload 热更）。
-- 两张表，每行一天（day 1..28），与现有 Java 常量表字段一一对应：
--   xy_daily_checkin_reward : day / icon_item_id / mesos / grants_json
--   xy_daily_gift_reward    : day / item_id / count / mesos
-- Manager.reload() 全量读表 → 28 天不可变快照原子替换。
-- 兼容语义（与魔女森林「严格 DB」不同）：表空/读取异常时回退到 DailyCheckinRewards /
-- DailyGiftRewards 里的 Java 常量表，保证升级前未执行本脚本也能正常开服发放。
-- 种子：与升级前常量表逐日一致，WHERE NOT EXISTS 幂等，仅初始化一次。
-- 运维执行一次即可；AI 不直接对生产库执行 DDL，只产出本脚本。
-- grants_json 格式：[{"itemId":2000000,"qty":5}, ...]（fastjson2 反序列化为 Grant[]）。
-- ============================================================

-- ---- 每日签到奖励表：28 天，每天 图标道具 + mesos + 发放列表(JSON) ----
CREATE TABLE IF NOT EXISTS `xy_daily_checkin_reward` (
  `id`           BIGINT(20)  NOT NULL AUTO_INCREMENT COMMENT '自增主键 ID',
  `day`          INT(11)     NOT NULL COMMENT '第几天 1..28（业务唯一键）',
  `icon_item_id` INT(11)     NOT NULL DEFAULT '0' COMMENT '展示图标道具 ID',
  `mesos`        BIGINT(20)  NOT NULL DEFAULT '0' COMMENT '额外金币',
  `grants_json`  TEXT        NULL COMMENT '发放物品列表 JSON：[{"itemId":2000000,"qty":5}]，空数组表示只发 mesos',
  `remark`       VARCHAR(255) DEFAULT NULL COMMENT '备注（道具说明，便于运维识别）',
  `create_time`  DATETIME    DEFAULT NULL,
  `update_time`  DATETIME    DEFAULT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uq_daily_checkin_day` (`day`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='每日签到 28 天奖励配置（Web 可配，DB 权威）';

-- 种子：与升级前 DailyCheckinRewards.DAYS 常量逐日一致
INSERT INTO `xy_daily_checkin_reward` (`day`,`icon_item_id`,`mesos`,`grants_json`,`remark`,`create_time`,`update_time`)
  SELECT 1,2000000,1000,'[{"itemId":2000000,"qty":5}]','红药水x5',NOW(),NOW() FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `xy_daily_checkin_reward` WHERE day=1);
INSERT INTO `xy_daily_checkin_reward` (`day`,`icon_item_id`,`mesos`,`grants_json`,`remark`,`create_time`,`update_time`)
  SELECT 2,2000001,2000,'[{"itemId":2000001,"qty":5}]','蓝药水x5',NOW(),NOW() FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `xy_daily_checkin_reward` WHERE day=2);
INSERT INTO `xy_daily_checkin_reward` (`day`,`icon_item_id`,`mesos`,`grants_json`,`remark`,`create_time`,`update_time`)
  SELECT 3,2000002,3000,'[{"itemId":2000002,"qty":3}]','橙药水x3',NOW(),NOW() FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `xy_daily_checkin_reward` WHERE day=3);
INSERT INTO `xy_daily_checkin_reward` (`day`,`icon_item_id`,`mesos`,`grants_json`,`remark`,`create_time`,`update_time`)
  SELECT 4,2000012,5000,'[{"itemId":2000012,"qty":3}]','万能药水x3',NOW(),NOW() FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `xy_daily_checkin_reward` WHERE day=4);
INSERT INTO `xy_daily_checkin_reward` (`day`,`icon_item_id`,`mesos`,`grants_json`,`remark`,`create_time`,`update_time`)
  SELECT 5,2000005,8000,'[{"itemId":2000005,"qty":10}]','力量药水x10',NOW(),NOW() FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `xy_daily_checkin_reward` WHERE day=5);
INSERT INTO `xy_daily_checkin_reward` (`day`,`icon_item_id`,`mesos`,`grants_json`,`remark`,`create_time`,`update_time`)
  SELECT 6,2000006,10000,'[{"itemId":2000006,"qty":10}]','敏捷药水x10',NOW(),NOW() FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `xy_daily_checkin_reward` WHERE day=6);
INSERT INTO `xy_daily_checkin_reward` (`day`,`icon_item_id`,`mesos`,`grants_json`,`remark`,`create_time`,`update_time`)
  SELECT 7,5220000,20000,'[{"itemId":5220000,"qty":1}]','Gachapon券x1',NOW(),NOW() FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `xy_daily_checkin_reward` WHERE day=7);
INSERT INTO `xy_daily_checkin_reward` (`day`,`icon_item_id`,`mesos`,`grants_json`,`remark`,`create_time`,`update_time`)
  SELECT 8,2000007,15000,'[{"itemId":2000007,"qty":10}]','智力药水x10',NOW(),NOW() FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `xy_daily_checkin_reward` WHERE day=8);
INSERT INTO `xy_daily_checkin_reward` (`day`,`icon_item_id`,`mesos`,`grants_json`,`remark`,`create_time`,`update_time`)
  SELECT 9,2000008,15000,'[{"itemId":2000008,"qty":10}]','运气药水x10',NOW(),NOW() FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `xy_daily_checkin_reward` WHERE day=9);
INSERT INTO `xy_daily_checkin_reward` (`day`,`icon_item_id`,`mesos`,`grants_json`,`remark`,`create_time`,`update_time`)
  SELECT 10,2040001,30000,'[{"itemId":2040001,"qty":3}]','好运卷x3',NOW(),NOW() FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `xy_daily_checkin_reward` WHERE day=10);
INSERT INTO `xy_daily_checkin_reward` (`day`,`icon_item_id`,`mesos`,`grants_json`,`remark`,`create_time`,`update_time`)
  SELECT 11,2040002,30000,'[{"itemId":2040002,"qty":3}]','装备保护卷x3',NOW(),NOW() FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `xy_daily_checkin_reward` WHERE day=11);
INSERT INTO `xy_daily_checkin_reward` (`day`,`icon_item_id`,`mesos`,`grants_json`,`remark`,`create_time`,`update_time`)
  SELECT 12,2041001,50000,'[{"itemId":2041001,"qty":2}]','武器攻击卷x2',NOW(),NOW() FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `xy_daily_checkin_reward` WHERE day=12);
INSERT INTO `xy_daily_checkin_reward` (`day`,`icon_item_id`,`mesos`,`grants_json`,`remark`,`create_time`,`update_time`)
  SELECT 13,2041002,50000,'[{"itemId":2041002,"qty":2}]','武器幸运卷x2',NOW(),NOW() FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `xy_daily_checkin_reward` WHERE day=13);
INSERT INTO `xy_daily_checkin_reward` (`day`,`icon_item_id`,`mesos`,`grants_json`,`remark`,`create_time`,`update_time`)
  SELECT 14,2340000,100000,'[{"itemId":2340000,"qty":10}]','白色卷轴x10',NOW(),NOW() FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `xy_daily_checkin_reward` WHERE day=14);
INSERT INTO `xy_daily_checkin_reward` (`day`,`icon_item_id`,`mesos`,`grants_json`,`remark`,`create_time`,`update_time`)
  SELECT 15,2340001,80000,'[{"itemId":2340001,"qty":5}]','黑色卷轴x5',NOW(),NOW() FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `xy_daily_checkin_reward` WHERE day=15);
INSERT INTO `xy_daily_checkin_reward` (`day`,`icon_item_id`,`mesos`,`grants_json`,`remark`,`create_time`,`update_time`)
  SELECT 16,2049100,120000,'[{"itemId":2049100,"qty":1}]','混沌卷轴x1',NOW(),NOW() FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `xy_daily_checkin_reward` WHERE day=16);
INSERT INTO `xy_daily_checkin_reward` (`day`,`icon_item_id`,`mesos`,`grants_json`,`remark`,`create_time`,`update_time`)
  SELECT 17,2049101,120000,'[{"itemId":2049101,"qty":1}]','高级混沌卷x1',NOW(),NOW() FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `xy_daily_checkin_reward` WHERE day=17);
INSERT INTO `xy_daily_checkin_reward` (`day`,`icon_item_id`,`mesos`,`grants_json`,`remark`,`create_time`,`update_time`)
  SELECT 18,5180000,150000,'[{"itemId":5180000,"qty":5}]','金喇叭x5',NOW(),NOW() FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `xy_daily_checkin_reward` WHERE day=18);
INSERT INTO `xy_daily_checkin_reward` (`day`,`icon_item_id`,`mesos`,`grants_json`,`remark`,`create_time`,`update_time`)
  SELECT 19,5180001,150000,'[{"itemId":5180001,"qty":5}]','银喇叭x5',NOW(),NOW() FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `xy_daily_checkin_reward` WHERE day=19);
INSERT INTO `xy_daily_checkin_reward` (`day`,`icon_item_id`,`mesos`,`grants_json`,`remark`,`create_time`,`update_time`)
  SELECT 20,2000005,1000000,'[{"itemId":2000005,"qty":100}]','力量药水x100 + 100万',NOW(),NOW() FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `xy_daily_checkin_reward` WHERE day=20);
INSERT INTO `xy_daily_checkin_reward` (`day`,`icon_item_id`,`mesos`,`grants_json`,`remark`,`create_time`,`update_time`)
  SELECT 21,2049102,200000,'[{"itemId":2049102,"qty":1}]','超级混沌卷x1',NOW(),NOW() FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `xy_daily_checkin_reward` WHERE day=21);
INSERT INTO `xy_daily_checkin_reward` (`day`,`icon_item_id`,`mesos`,`grants_json`,`remark`,`create_time`,`update_time`)
  SELECT 22,2049300,200000,'[{"itemId":2049300,"qty":1}]','潜力卷x1',NOW(),NOW() FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `xy_daily_checkin_reward` WHERE day=22);
INSERT INTO `xy_daily_checkin_reward` (`day`,`icon_item_id`,`mesos`,`grants_json`,`remark`,`create_time`,`update_time`)
  SELECT 23,2040013,200000,'[{"itemId":2040013,"qty":3}]','守护卷x3',NOW(),NOW() FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `xy_daily_checkin_reward` WHERE day=23);
INSERT INTO `xy_daily_checkin_reward` (`day`,`icon_item_id`,`mesos`,`grants_json`,`remark`,`create_time`,`update_time`)
  SELECT 24,2040014,200000,'[{"itemId":2040014,"qty":3}]','热情卷x3',NOW(),NOW() FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `xy_daily_checkin_reward` WHERE day=24);
INSERT INTO `xy_daily_checkin_reward` (`day`,`icon_item_id`,`mesos`,`grants_json`,`remark`,`create_time`,`update_time`)
  SELECT 25,2040015,250000,'[{"itemId":2040015,"qty":3}]','智慧的卷x3',NOW(),NOW() FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `xy_daily_checkin_reward` WHERE day=25);
INSERT INTO `xy_daily_checkin_reward` (`day`,`icon_item_id`,`mesos`,`grants_json`,`remark`,`create_time`,`update_time`)
  SELECT 26,2340000,500000,'[{"itemId":2340000,"qty":20}]','白色卷轴x20',NOW(),NOW() FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `xy_daily_checkin_reward` WHERE day=26);
INSERT INTO `xy_daily_checkin_reward` (`day`,`icon_item_id`,`mesos`,`grants_json`,`remark`,`create_time`,`update_time`)
  SELECT 27,5220000,500000,'[{"itemId":5220000,"qty":3}]','Gachapon券x3',NOW(),NOW() FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `xy_daily_checkin_reward` WHERE day=27);
INSERT INTO `xy_daily_checkin_reward` (`day`,`icon_item_id`,`mesos`,`grants_json`,`remark`,`create_time`,`update_time`)
  SELECT 28,2000000,2000000,'[{"itemId":2000000,"qty":99}]','红药水x99 + 200万',NOW(),NOW() FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `xy_daily_checkin_reward` WHERE day=28);

-- ---- 每日礼物奖励表：28 天，每天 道具 + 数量 + mesos ----
CREATE TABLE IF NOT EXISTS `xy_daily_gift_reward` (
  `id`          BIGINT(20)   NOT NULL AUTO_INCREMENT COMMENT '自增主键 ID',
  `day`         INT(11)      NOT NULL COMMENT '第几天 1..28（业务唯一键）',
  `item_id`     INT(11)      NOT NULL DEFAULT '0' COMMENT '奖励道具 ID',
  `count`       INT(11)      NOT NULL DEFAULT '0' COMMENT '道具数量',
  `mesos`       BIGINT(20)   NOT NULL DEFAULT '0' COMMENT '额外金币',
  `remark`      VARCHAR(255) DEFAULT NULL COMMENT '备注（道具说明，便于运维识别）',
  `create_time` DATETIME     DEFAULT NULL,
  `update_time` DATETIME     DEFAULT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uq_daily_gift_day` (`day`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='每日礼物 28 天奖励配置（Web 可配，DB 权威）';

-- 种子：与升级前 DailyGiftRewards.DAYS 常量逐日一致
INSERT INTO `xy_daily_gift_reward` (`day`,`item_id`,`count`,`mesos`,`remark`,`create_time`,`update_time`)
  SELECT 1,2000000,5,1000,'红药水x5',NOW(),NOW() FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `xy_daily_gift_reward` WHERE day=1);
INSERT INTO `xy_daily_gift_reward` (`day`,`item_id`,`count`,`mesos`,`remark`,`create_time`,`update_time`)
  SELECT 2,2000001,5,2000,'蓝药水x5',NOW(),NOW() FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `xy_daily_gift_reward` WHERE day=2);
INSERT INTO `xy_daily_gift_reward` (`day`,`item_id`,`count`,`mesos`,`remark`,`create_time`,`update_time`)
  SELECT 3,2000002,3,3000,'橙药水x3',NOW(),NOW() FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `xy_daily_gift_reward` WHERE day=3);
INSERT INTO `xy_daily_gift_reward` (`day`,`item_id`,`count`,`mesos`,`remark`,`create_time`,`update_time`)
  SELECT 4,2000012,3,5000,'万能药水x3',NOW(),NOW() FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `xy_daily_gift_reward` WHERE day=4);
INSERT INTO `xy_daily_gift_reward` (`day`,`item_id`,`count`,`mesos`,`remark`,`create_time`,`update_time`)
  SELECT 5,2000005,10,8000,'力量药水x10',NOW(),NOW() FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `xy_daily_gift_reward` WHERE day=5);
INSERT INTO `xy_daily_gift_reward` (`day`,`item_id`,`count`,`mesos`,`remark`,`create_time`,`update_time`)
  SELECT 6,2000006,10,10000,'敏捷药水x10',NOW(),NOW() FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `xy_daily_gift_reward` WHERE day=6);
INSERT INTO `xy_daily_gift_reward` (`day`,`item_id`,`count`,`mesos`,`remark`,`create_time`,`update_time`)
  SELECT 7,5220000,1,20000,'Gachapon券x1',NOW(),NOW() FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `xy_daily_gift_reward` WHERE day=7);
INSERT INTO `xy_daily_gift_reward` (`day`,`item_id`,`count`,`mesos`,`remark`,`create_time`,`update_time`)
  SELECT 8,2000007,10,15000,'智力药水x10',NOW(),NOW() FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `xy_daily_gift_reward` WHERE day=8);
INSERT INTO `xy_daily_gift_reward` (`day`,`item_id`,`count`,`mesos`,`remark`,`create_time`,`update_time`)
  SELECT 9,2000008,10,15000,'运气药水x10',NOW(),NOW() FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `xy_daily_gift_reward` WHERE day=9);
INSERT INTO `xy_daily_gift_reward` (`day`,`item_id`,`count`,`mesos`,`remark`,`create_time`,`update_time`)
  SELECT 10,2040001,3,30000,'好运卷x3',NOW(),NOW() FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `xy_daily_gift_reward` WHERE day=10);
INSERT INTO `xy_daily_gift_reward` (`day`,`item_id`,`count`,`mesos`,`remark`,`create_time`,`update_time`)
  SELECT 11,2040002,3,30000,'装备保护卷x3',NOW(),NOW() FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `xy_daily_gift_reward` WHERE day=11);
INSERT INTO `xy_daily_gift_reward` (`day`,`item_id`,`count`,`mesos`,`remark`,`create_time`,`update_time`)
  SELECT 12,2041001,2,50000,'武器攻击卷x2',NOW(),NOW() FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `xy_daily_gift_reward` WHERE day=12);
INSERT INTO `xy_daily_gift_reward` (`day`,`item_id`,`count`,`mesos`,`remark`,`create_time`,`update_time`)
  SELECT 13,2041002,2,50000,'武器幸运卷x2',NOW(),NOW() FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `xy_daily_gift_reward` WHERE day=13);
INSERT INTO `xy_daily_gift_reward` (`day`,`item_id`,`count`,`mesos`,`remark`,`create_time`,`update_time`)
  SELECT 14,2340000,10,100000,'白色卷轴x10',NOW(),NOW() FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `xy_daily_gift_reward` WHERE day=14);
INSERT INTO `xy_daily_gift_reward` (`day`,`item_id`,`count`,`mesos`,`remark`,`create_time`,`update_time`)
  SELECT 15,2340001,5,80000,'黑色卷轴x5',NOW(),NOW() FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `xy_daily_gift_reward` WHERE day=15);
INSERT INTO `xy_daily_gift_reward` (`day`,`item_id`,`count`,`mesos`,`remark`,`create_time`,`update_time`)
  SELECT 16,2049100,1,120000,'混沌卷轴x1',NOW(),NOW() FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `xy_daily_gift_reward` WHERE day=16);
INSERT INTO `xy_daily_gift_reward` (`day`,`item_id`,`count`,`mesos`,`remark`,`create_time`,`update_time`)
  SELECT 17,2049101,1,120000,'高级混沌卷x1',NOW(),NOW() FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `xy_daily_gift_reward` WHERE day=17);
INSERT INTO `xy_daily_gift_reward` (`day`,`item_id`,`count`,`mesos`,`remark`,`create_time`,`update_time`)
  SELECT 18,5180000,5,150000,'金喇叭x5',NOW(),NOW() FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `xy_daily_gift_reward` WHERE day=18);
INSERT INTO `xy_daily_gift_reward` (`day`,`item_id`,`count`,`mesos`,`remark`,`create_time`,`update_time`)
  SELECT 19,5180001,5,150000,'银喇叭x5',NOW(),NOW() FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `xy_daily_gift_reward` WHERE day=19);
INSERT INTO `xy_daily_gift_reward` (`day`,`item_id`,`count`,`mesos`,`remark`,`create_time`,`update_time`)
  SELECT 20,2000005,100,1000000,'力量药水x100 + 100万',NOW(),NOW() FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `xy_daily_gift_reward` WHERE day=20);
INSERT INTO `xy_daily_gift_reward` (`day`,`item_id`,`count`,`mesos`,`remark`,`create_time`,`update_time`)
  SELECT 21,2049102,1,200000,'超级混沌卷x1',NOW(),NOW() FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `xy_daily_gift_reward` WHERE day=21);
INSERT INTO `xy_daily_gift_reward` (`day`,`item_id`,`count`,`mesos`,`remark`,`create_time`,`update_time`)
  SELECT 22,2049300,1,200000,'潜力卷x1',NOW(),NOW() FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `xy_daily_gift_reward` WHERE day=22);
INSERT INTO `xy_daily_gift_reward` (`day`,`item_id`,`count`,`mesos`,`remark`,`create_time`,`update_time`)
  SELECT 23,2040013,3,200000,'守护卷x3',NOW(),NOW() FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `xy_daily_gift_reward` WHERE day=23);
INSERT INTO `xy_daily_gift_reward` (`day`,`item_id`,`count`,`mesos`,`remark`,`create_time`,`update_time`)
  SELECT 24,2040014,3,200000,'热情卷x3',NOW(),NOW() FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `xy_daily_gift_reward` WHERE day=24);
INSERT INTO `xy_daily_gift_reward` (`day`,`item_id`,`count`,`mesos`,`remark`,`create_time`,`update_time`)
  SELECT 25,2040015,3,250000,'智慧的卷x3',NOW(),NOW() FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `xy_daily_gift_reward` WHERE day=25);
INSERT INTO `xy_daily_gift_reward` (`day`,`item_id`,`count`,`mesos`,`remark`,`create_time`,`update_time`)
  SELECT 26,2340000,20,500000,'白色卷轴x20',NOW(),NOW() FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `xy_daily_gift_reward` WHERE day=26);
INSERT INTO `xy_daily_gift_reward` (`day`,`item_id`,`count`,`mesos`,`remark`,`create_time`,`update_time`)
  SELECT 27,5220000,3,500000,'Gachapon券x3',NOW(),NOW() FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `xy_daily_gift_reward` WHERE day=27);
INSERT INTO `xy_daily_gift_reward` (`day`,`item_id`,`count`,`mesos`,`remark`,`create_time`,`update_time`)
  SELECT 28,2000000,99,2000000,'红药水x99 + 200万',NOW(),NOW() FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `xy_daily_gift_reward` WHERE day=28);
