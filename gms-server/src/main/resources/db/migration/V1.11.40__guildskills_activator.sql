-- ============================================================================
-- V1.11.40 — guildskills 增加 activator 列 + 接 DB（197 TMS280 公会技能移植）
-- 来源（197 只读实读）：
--   - MapleGuildSkill.java:10   public String activator（激活者名）
--   - MapleGuild.java:227       new MapleGuildSkill(skillId, level, timestamp, purchaser, "")
--   - MapleGuild.java:491-499   INSERT INTO guildskills(guildid,skillid,level,timestamp,purchaser)
--                               注意 197 原版 INSERT 未含 activator（读库时 activator 恒空），
--                               s9 补齐该列以持久化激活者（activateSkill 会写）。
-- 幂等：information_schema 守卫，避免 live 库已手工 ALTER 时重复 ADD 失败。
-- ============================================================================

SET @col_exists = (
  SELECT COUNT(*) FROM information_schema.COLUMNS
  WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'guildskills' AND COLUMN_NAME = 'activator'
);
SET @sql = IF(@col_exists = 0,
  'ALTER TABLE `guildskills` ADD COLUMN `activator` VARCHAR(64) NOT NULL DEFAULT '''' COMMENT ''激活者角色名（197 activator）'' AFTER `purchaser`',
  'SELECT 1'
);
PREPARE stmt FROM @sql;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;
