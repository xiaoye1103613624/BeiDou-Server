-- ============================================================================
-- V1.11.32 — V 矩阵核心（V Core）数据表（197 TMS280 VCoreSkillEntry 移植）
-- 来源：197 VCoreSkillEntry.java(188) 字段（第 6-15 行）：
--       vcoreid / level / exp / skill1 / skill2 / skill3 / dateExpire / slot / index / lock
--       辅助来源：VMatrixSlotEntry.java(70) slot/index/extend/unlock；
--                 VMatrixOptionBans.java(145) 配置；VCoreDataEntry.java(89) 模板。
-- 命名：沿用 s9 现有小写表名 + camelCase 列名风格（参考 V1.11.31__familiar.sql）。
-- 状态：本脚本只落文件，不执行；当前 VCoreService 用 ConcurrentHashMap 缓存代替 DB 读写
--       （简化点，见 VCoreService 类注释）；何时执行/接 DAO 由 lead 决定。
-- ============================================================================

-- ----------------------------------------------------------------------------
-- 玩家 V 核心主表（一枚核心一行；对应 197 内存中一个 VCoreSkillEntry）
-- ----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `vcores` (
  `id`          BIGINT NOT NULL AUTO_INCREMENT COMMENT '自增主键（s9 本地；197 VCoreSkillEntry 无独立 id，用 vcoreid 作实例 id）',
  `characterid` INT NOT NULL COMMENT '拥有者角色 ID（197 player.getVCoreSkill() 的拥有者）',
  `vcoreid`     INT NOT NULL COMMENT '核心模板/实例 ID（197 vcoreid；getType()=vcoreid/10000000-1）',
  `skill1`      INT NOT NULL DEFAULT 0 COMMENT '技能1 ID（197 skill1）',
  `skill2`      INT NOT NULL DEFAULT 0 COMMENT '技能2 ID（197 skill2）',
  `skill3`      INT NOT NULL DEFAULT 0 COMMENT '技能3 ID（197 skill3）',
  `level`       TINYINT NOT NULL DEFAULT 0 COMMENT '核心等级 0-25（197 level，上限见 levelUP）',
  `exp`         INT NOT NULL DEFAULT 0 COMMENT '当前经验（197 exp）',
  `dateexpire`  BIGINT NOT NULL DEFAULT -1 COMMENT '过期时间戳（197 dateExpire，-1=永不过期）',
  `slot`        TINYINT NOT NULL DEFAULT 0 COMMENT '位置状态：0=未装备 1=已装备 2=已激活（197 slot）',
  `idx`         INT NOT NULL DEFAULT -1 COMMENT 'V 矩阵栏位下标（197 index；idx 规避 MySQL INDEX 保留词）',
  `lock`        TINYINT NOT NULL DEFAULT 0 COMMENT '锁定标记 0/1（197 lock）',
  PRIMARY KEY (`id`),
  KEY `idx_vcores_char` (`characterid`),
  KEY `idx_vcores_vcoreid` (`vcoreid`),
  KEY `idx_vcores_char_slot` (`characterid`, `slot`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='玩家 V 矩阵核心表（197 VCoreSkillEntry 移植）';

-- ----------------------------------------------------------------------------
-- 玩家 V 矩阵栏位表（197 VMatrixSlotEntry：slot/index/extend/unlock）
-- ----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `vmatrixslots` (
  `characterid` INT NOT NULL COMMENT '角色 ID',
  `slot`        INT NOT NULL COMMENT '栏位下标（197 VMatrixSlotEntry.slot）',
  `index`       INT NOT NULL DEFAULT -1 COMMENT '该栏位放入的核心实例 id（197 index，-1=空）',
  `extend`      INT NOT NULL DEFAULT 0 COMMENT '栏位增强等级 0-5（197 extend，上限 equipSlotEnhanceMax=5）',
  `unlock`      TINYINT NOT NULL DEFAULT 0 COMMENT '是否解锁 0/1（197 unlock）',
  PRIMARY KEY (`characterid`, `slot`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='玩家 V 矩阵栏位表（197 VMatrixSlotEntry 移植）';

-- ----------------------------------------------------------------------------
-- 玩家 V 核心碎片余额（197 player.gainVCraftCore / OneInfo 1477 count 简化）
-- ----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `vcorefragments` (
  `characterid` INT NOT NULL COMMENT '角色 ID',
  `fragments`   INT NOT NULL DEFAULT 0 COMMENT '核心碎片数量（197 VCraftCore / 制作材料）',
  PRIMARY KEY (`characterid`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='玩家 V 核心碎片余额（简化表，197 OneInfo 1477 的替代）';
