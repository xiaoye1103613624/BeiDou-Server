-- ============================================================================
-- V1.11.33 — HEXA 矩阵（6 转）数据表（TMS 282.3 → s9 移植）
-- 来源（均已实读，行号级）：
--   - evidence/tms282/HexaSkill.java:22-74：hexaskills 表 charid/skillid/slv/enabled/disabled
--   - evidence/tms282/HexaStat.java:23-94：hexastats 表 charid/index/coreid/stat0/level0..stat2/level2
-- 命名：沿用 s9 现有小写表名 + camelCase 列名风格（参考 V1.11.32__vcore.sql）。
--
-- ⚠️ 状态（门禁17）：本脚本【只落文件不执行】——不连库、不跑 DDL/DML。
--    实际执行需用户确认数据库通道后手动执行；HexaDAO 全部访问 best-effort，
--    表未建时 WARN 降级，不影响登录/存盘/其它玩法。
-- ============================================================================

-- ----------------------------------------------------------------------------
-- 玩家 HEXA 核心技能表（一枚 6 转技能一行；TMS282 HexaSkill）
-- ----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `hexaskills` (
  `id`       BIGINT NOT NULL AUTO_INCREMENT COMMENT '自增主键（TMS282 HexaSkill.id）',
  `charid`   INT NOT NULL COMMENT '拥有者角色 ID（TMS282 charId）',
  `skillid`  INT NOT NULL COMMENT '6 转技能 ID，取 core→connectSkill（TMS282 skillId；如 1141500）',
  `slv`      INT NOT NULL DEFAULT 0 COMMENT '技能等级 0-30（TMS282 skillLevel；满级由快速转职.js 赋予）',
  `enabled`  TINYINT NOT NULL DEFAULT 1 COMMENT '是否启用 0/1（TMS282 isEnabled）',
  `disabled` TINYINT NOT NULL DEFAULT 0 COMMENT '是否禁用 0/1（TMS282 isDiabled）',
  PRIMARY KEY (`id`),
  KEY `idx_hexaskills_char` (`charid`),
  KEY `idx_hexaskills_char_skill` (`charid`, `skillid`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='玩家 HEXA 核心技能表（TMS282 HexaSkill 移植）';

-- ----------------------------------------------------------------------------
-- 玩家 HEXA 属性核心表（一个 preset 一行；TMS282 HexaStat）
-- ----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `hexastats` (
  `id`      BIGINT NOT NULL AUTO_INCREMENT COMMENT '自增主键（TMS282 HexaStat.id）',
  `charid`  INT NOT NULL COMMENT '拥有者角色 ID（TMS282 charId）',
  `index`   INT NOT NULL COMMENT '预设槽位 0/1/2（TMS282 preset；DB 列名 index）',
  `coreid`  INT NOT NULL DEFAULT 0 COMMENT '属性核心 ID 50000000/1/2（TMS282 coreId）',
  `stat0`   INT NOT NULL DEFAULT -1 COMMENT '属性槽0类型（-1=空；TMS282 stat0）',
  `level0`  INT NOT NULL DEFAULT 0 COMMENT '属性槽0等级（TMS282 level0）',
  `stat1`   INT NOT NULL DEFAULT -1 COMMENT '属性槽1类型（TMS282 stat1）',
  `level1`  INT NOT NULL DEFAULT 0 COMMENT '属性槽1等级（TMS282 level1）',
  `stat2`   INT NOT NULL DEFAULT -1 COMMENT '属性槽2类型（TMS282 stat2）',
  `level2`  INT NOT NULL DEFAULT 0 COMMENT '属性槽2等级（TMS282 level2）',
  PRIMARY KEY (`id`),
  KEY `idx_hexastats_char` (`charid`),
  UNIQUE KEY `uk_hexastats_char_index` (`charid`, `index`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='玩家 HEXA 属性核心表（TMS282 HexaStat 移植）';
