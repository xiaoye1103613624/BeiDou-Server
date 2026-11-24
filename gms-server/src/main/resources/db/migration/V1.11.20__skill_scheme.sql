-- ============================================================================
-- 技改方案管理（2026-11-23）
-- skill_scheme       方案头：kind=CLIENT_BASELINE(只读第一版) / EDITABLE(可编辑副本)
-- skill_scheme_entry 方案明细：每技能每等级的字段 JSON
--
-- 版本语义：第一版从客户端 Data 初始化，标签固定「客户端版本」，locked=1；
--          只能 copy 出 EDITABLE 方案；EDITABLE.baseline_id 永远指向第一版，
--          diff / 运行时覆盖只对第一版，避免多基准混乱。
-- 幂等：CREATE TABLE IF NOT EXISTS；Flyway 重放不会重复建表。
-- ============================================================================

CREATE TABLE IF NOT EXISTS `skill_scheme` (
  `id`            BIGINT       NOT NULL AUTO_INCREMENT,
  `name`          VARCHAR(128) NOT NULL COMMENT '方案名；基线固定展示「客户端版本」',
  `kind`          VARCHAR(20)  NOT NULL DEFAULT 'EDITABLE' COMMENT 'CLIENT_BASELINE / EDITABLE',
  `baseline_id`   BIGINT       DEFAULT NULL COMMENT 'diff 基准方案id；EDITABLE 恒指向第一版；基线自身为NULL',
  `parent_id`     BIGINT       DEFAULT NULL COMMENT '复制来源方案id（仅溯源，不参与diff）',
  `active`        TINYINT      NOT NULL DEFAULT 0 COMMENT '1=当前激活（全局仅一份）',
  `locked`        TINYINT      NOT NULL DEFAULT 0 COMMENT '1=只读（客户端版本），拒 updateEntry',
  `source_dir`    VARCHAR(512) DEFAULT NULL COMMENT '初始化来源目录（客户端 Data 根）',
  `content_hash`  VARCHAR(64)  DEFAULT NULL COMMENT '基线内容校验和；重初始化后供副本提示语义漂移',
  `remark`        VARCHAR(256) DEFAULT NULL,
  `create_time`   DATETIME     DEFAULT NULL,
  `update_time`   DATETIME     DEFAULT NULL,
  PRIMARY KEY (`id`),
  KEY `idx_skill_scheme_baseline` (`baseline_id`),
  KEY `idx_skill_scheme_active` (`active`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='技改方案头（第一版只读，副本可编辑）';

CREATE TABLE IF NOT EXISTS `skill_scheme_entry` (
  `id`          BIGINT       NOT NULL AUTO_INCREMENT,
  `scheme_id`   BIGINT       NOT NULL,
  `skill_id`    INT          NOT NULL,
  `skill_level` INT          NOT NULL COMMENT '1..maxLevel',
  `fields_json` TEXT         NOT NULL COMMENT '字段JSON：{damage,attackCount,mpCon,time,...}',
  `create_time` DATETIME     DEFAULT NULL,
  `update_time` DATETIME     DEFAULT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_skill_scheme_entry` (`scheme_id`, `skill_id`, `skill_level`),
  KEY `idx_skill_scheme_entry_scheme` (`scheme_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='技改方案明细（技能×等级×字段JSON）';
