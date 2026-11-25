-- ============================================================================
-- V1.11.34 — 公会技能数据表（197 TMS280 公会技能移植）
-- 来源（197 只读参考，均已实读，行号对应 197 源）：
--   - src/handling/world/guild/MapleGuild.java:214
--       SELECT * FROM guildskills WHERE guildid = ?
--   - src/handling/world/guild/MapleGuild.java:486-500
--       DELETE FROM guildskills WHERE guildid = ?
--       INSERT INTO guildskills(`guildid`,`skillid`,`level`,`timestamp`,`purchaser`) VALUES(?,?,?,?,?)
--       ps.setInt(2, j.skillID); ps.setByte(3, (byte) j.level);
--       ps.setLong(4, j.timestamp); ps.setString(5, j.purchaser);
--   - src/handling/world/guild/MapleGuild.java:219
--       skillId < 91000000 → 非公会技能（197 直接解散公会；本移植只校验不入表）
--   - src/handling/world/guild/MapleGuildSkill.java:8-12
--       skillID(int) / purchaser(String) / timestamp(long) / level(int)
-- 命名：沿用 197 表名 `guildskills` 与列名（小写），保持与 197 迁移数据兼容；
--       s9 表风格参考 V1.0.15__create_guilds.sql（guilds/GP）与 V1.11.33（INT/BIGINT/utf8mb4）。
-- 状态：本脚本只落文件，不执行；当前 GuildSkillService 用 ConcurrentHashMap 缓存代替
--       DB 读写（简化点，见 GuildSkillService 类注释）；执行时机/接 DAO 由 lead 决定。
-- ============================================================================

CREATE TABLE IF NOT EXISTS `guildskills` (
  `guildid`    INT NOT NULL COMMENT '公会 ID（197 guildid；对应 s9 guilds.id）',
  `skillid`    INT NOT NULL COMMENT '公会技能 ID（197 skillid；校验 >= 91000000，见 MapleGuild.java:219）',
  `level`      TINYINT NOT NULL DEFAULT 0 COMMENT '技能等级（197 MapleGuild.java:495 以 setByte 写入，范围 0-127）',
  `timestamp`  BIGINT NOT NULL DEFAULT -1 COMMENT '技能到期时间戳（毫秒；197 period<=0 时写 -1，见 MapleGuild.java:1261-1263）',
  `purchaser`  VARCHAR(64) NOT NULL DEFAULT '' COMMENT '购买者角色名（197 purchaser；MapleGuildSkill.java:9）',
  PRIMARY KEY (`guildid`, `skillid`),
  KEY `idx_guildskills_guildid` (`guildid`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='公会技能表（197 TMS280 guildskills 移植；只落文件未执行）';
