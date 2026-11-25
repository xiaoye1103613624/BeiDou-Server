-- ============================================================
-- V1.11.35 — 火花（NirvanaFlame）19 维属性持久化（2026-11-25）
-- 背景：FlameRollHandler.roll() 已把 19 维火花写入 Equip.nirvanaFlame，
--       但 inventoryequipment 只有 spark 单列（词条 id），重登后 19 维全丢。
-- 目标：inventoryequipment 增 19 个 SMALLINT 列，DEFAULT 0（旧装备读出 0 = 无该词条）。
-- 列对应 NirvanaFlame.java:30-48 的 19 字段，逐字同名；短值域 short，SMALLINT 足够。
-- 幂等：沿用 V1.11.15 / V1.11.30 的 information_schema + PREPARE 守卫，
--       live 库手工加过列也能通过；本文件只落盘，不手工执行 DB（Flyway 管理）。
-- 兼容：不改 wire 槽位/枚举/opcode；spark 列保留（FlameRollHandler 写代表 id）。
-- ============================================================

SET @db := DATABASE();

-- nstr（力量）
SET @exists := (
  SELECT COUNT(*) FROM information_schema.COLUMNS
  WHERE TABLE_SCHEMA = @db AND TABLE_NAME = 'inventoryequipment' AND COLUMN_NAME = 'nstr'
);
SET @sql := IF(@exists = 0,
  'ALTER TABLE `inventoryequipment` ADD COLUMN `nstr` SMALLINT NOT NULL DEFAULT 0 COMMENT ''火花：力量 +N'' AFTER `spark`',
  'SELECT 1');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- ndex（敏捷）
SET @exists := (
  SELECT COUNT(*) FROM information_schema.COLUMNS
  WHERE TABLE_SCHEMA = @db AND TABLE_NAME = 'inventoryequipment' AND COLUMN_NAME = 'ndex'
);
SET @sql := IF(@exists = 0,
  'ALTER TABLE `inventoryequipment` ADD COLUMN `ndex` SMALLINT NOT NULL DEFAULT 0 COMMENT ''火花：敏捷 +N'' AFTER `nstr`',
  'SELECT 1');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- nint（智力）
SET @exists := (
  SELECT COUNT(*) FROM information_schema.COLUMNS
  WHERE TABLE_SCHEMA = @db AND TABLE_NAME = 'inventoryequipment' AND COLUMN_NAME = 'nint'
);
SET @sql := IF(@exists = 0,
  'ALTER TABLE `inventoryequipment` ADD COLUMN `nint` SMALLINT NOT NULL DEFAULT 0 COMMENT ''火花：智力 +N'' AFTER `ndex`',
  'SELECT 1');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- nluk（运气）
SET @exists := (
  SELECT COUNT(*) FROM information_schema.COLUMNS
  WHERE TABLE_SCHEMA = @db AND TABLE_NAME = 'inventoryequipment' AND COLUMN_NAME = 'nluk'
);
SET @sql := IF(@exists = 0,
  'ALTER TABLE `inventoryequipment` ADD COLUMN `nluk` SMALLINT NOT NULL DEFAULT 0 COMMENT ''火花：运气 +N'' AFTER `nint`',
  'SELECT 1');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- nhp（最大HP）
SET @exists := (
  SELECT COUNT(*) FROM information_schema.COLUMNS
  WHERE TABLE_SCHEMA = @db AND TABLE_NAME = 'inventoryequipment' AND COLUMN_NAME = 'nhp'
);
SET @sql := IF(@exists = 0,
  'ALTER TABLE `inventoryequipment` ADD COLUMN `nhp` SMALLINT NOT NULL DEFAULT 0 COMMENT ''火花：最大HP +N'' AFTER `nluk`',
  'SELECT 1');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- nmp（最大MP）
SET @exists := (
  SELECT COUNT(*) FROM information_schema.COLUMNS
  WHERE TABLE_SCHEMA = @db AND TABLE_NAME = 'inventoryequipment' AND COLUMN_NAME = 'nmp'
);
SET @sql := IF(@exists = 0,
  'ALTER TABLE `inventoryequipment` ADD COLUMN `nmp` SMALLINT NOT NULL DEFAULT 0 COMMENT ''火花：最大MP +N'' AFTER `nhp`',
  'SELECT 1');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- nwatk（物理攻击力）
SET @exists := (
  SELECT COUNT(*) FROM information_schema.COLUMNS
  WHERE TABLE_SCHEMA = @db AND TABLE_NAME = 'inventoryequipment' AND COLUMN_NAME = 'nwatk'
);
SET @sql := IF(@exists = 0,
  'ALTER TABLE `inventoryequipment` ADD COLUMN `nwatk` SMALLINT NOT NULL DEFAULT 0 COMMENT ''火花：物理攻击力 +N'' AFTER `nmp`',
  'SELECT 1');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- nmatk（魔法攻击力）
SET @exists := (
  SELECT COUNT(*) FROM information_schema.COLUMNS
  WHERE TABLE_SCHEMA = @db AND TABLE_NAME = 'inventoryequipment' AND COLUMN_NAME = 'nmatk'
);
SET @sql := IF(@exists = 0,
  'ALTER TABLE `inventoryequipment` ADD COLUMN `nmatk` SMALLINT NOT NULL DEFAULT 0 COMMENT ''火花：魔法攻击力 +N'' AFTER `nwatk`',
  'SELECT 1');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- nwdef（物理防御力）
SET @exists := (
  SELECT COUNT(*) FROM information_schema.COLUMNS
  WHERE TABLE_SCHEMA = @db AND TABLE_NAME = 'inventoryequipment' AND COLUMN_NAME = 'nwdef'
);
SET @sql := IF(@exists = 0,
  'ALTER TABLE `inventoryequipment` ADD COLUMN `nwdef` SMALLINT NOT NULL DEFAULT 0 COMMENT ''火花：物理防御力 +N'' AFTER `nmatk`',
  'SELECT 1');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- nmdef（魔法防御力）
SET @exists := (
  SELECT COUNT(*) FROM information_schema.COLUMNS
  WHERE TABLE_SCHEMA = @db AND TABLE_NAME = 'inventoryequipment' AND COLUMN_NAME = 'nmdef'
);
SET @sql := IF(@exists = 0,
  'ALTER TABLE `inventoryequipment` ADD COLUMN `nmdef` SMALLINT NOT NULL DEFAULT 0 COMMENT ''火花：魔法防御力 +N'' AFTER `nwdef`',
  'SELECT 1');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- nacc（命中值）
SET @exists := (
  SELECT COUNT(*) FROM information_schema.COLUMNS
  WHERE TABLE_SCHEMA = @db AND TABLE_NAME = 'inventoryequipment' AND COLUMN_NAME = 'nacc'
);
SET @sql := IF(@exists = 0,
  'ALTER TABLE `inventoryequipment` ADD COLUMN `nacc` SMALLINT NOT NULL DEFAULT 0 COMMENT ''火花：命中值 +N'' AFTER `nmdef`',
  'SELECT 1');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- navoid（回避值）
SET @exists := (
  SELECT COUNT(*) FROM information_schema.COLUMNS
  WHERE TABLE_SCHEMA = @db AND TABLE_NAME = 'inventoryequipment' AND COLUMN_NAME = 'navoid'
);
SET @sql := IF(@exists = 0,
  'ALTER TABLE `inventoryequipment` ADD COLUMN `navoid` SMALLINT NOT NULL DEFAULT 0 COMMENT ''火花：回避值 +N'' AFTER `nacc`',
  'SELECT 1');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- nhands（手套攻击力）
SET @exists := (
  SELECT COUNT(*) FROM information_schema.COLUMNS
  WHERE TABLE_SCHEMA = @db AND TABLE_NAME = 'inventoryequipment' AND COLUMN_NAME = 'nhands'
);
SET @sql := IF(@exists = 0,
  'ALTER TABLE `inventoryequipment` ADD COLUMN `nhands` SMALLINT NOT NULL DEFAULT 0 COMMENT ''火花：手套攻击力 +N'' AFTER `navoid`',
  'SELECT 1');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- nspeed（移动速度）
SET @exists := (
  SELECT COUNT(*) FROM information_schema.COLUMNS
  WHERE TABLE_SCHEMA = @db AND TABLE_NAME = 'inventoryequipment' AND COLUMN_NAME = 'nspeed'
);
SET @sql := IF(@exists = 0,
  'ALTER TABLE `inventoryequipment` ADD COLUMN `nspeed` SMALLINT NOT NULL DEFAULT 0 COMMENT ''火花：移动速度 +N'' AFTER `nhands`',
  'SELECT 1');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- njump（跳跃力）
SET @exists := (
  SELECT COUNT(*) FROM information_schema.COLUMNS
  WHERE TABLE_SCHEMA = @db AND TABLE_NAME = 'inventoryequipment' AND COLUMN_NAME = 'njump'
);
SET @sql := IF(@exists = 0,
  'ALTER TABLE `inventoryequipment` ADD COLUMN `njump` SMALLINT NOT NULL DEFAULT 0 COMMENT ''火花：跳跃力 +N'' AFTER `nspeed`',
  'SELECT 1');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- nbossDamage（BOSS伤害%）
SET @exists := (
  SELECT COUNT(*) FROM information_schema.COLUMNS
  WHERE TABLE_SCHEMA = @db AND TABLE_NAME = 'inventoryequipment' AND COLUMN_NAME = 'nbossDamage'
);
SET @sql := IF(@exists = 0,
  'ALTER TABLE `inventoryequipment` ADD COLUMN `nbossDamage` SMALLINT NOT NULL DEFAULT 0 COMMENT ''火花：BOSS伤害 +N%'' AFTER `njump`',
  'SELECT 1');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- nignorePDR（无视防御率%）
SET @exists := (
  SELECT COUNT(*) FROM information_schema.COLUMNS
  WHERE TABLE_SCHEMA = @db AND TABLE_NAME = 'inventoryequipment' AND COLUMN_NAME = 'nignorePDR'
);
SET @sql := IF(@exists = 0,
  'ALTER TABLE `inventoryequipment` ADD COLUMN `nignorePDR` SMALLINT NOT NULL DEFAULT 0 COMMENT ''火花：无视防御率 +N%'' AFTER `nbossDamage`',
  'SELECT 1');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- ntotalDamage（总伤害%）
SET @exists := (
  SELECT COUNT(*) FROM information_schema.COLUMNS
  WHERE TABLE_SCHEMA = @db AND TABLE_NAME = 'inventoryequipment' AND COLUMN_NAME = 'ntotalDamage'
);
SET @sql := IF(@exists = 0,
  'ALTER TABLE `inventoryequipment` ADD COLUMN `ntotalDamage` SMALLINT NOT NULL DEFAULT 0 COMMENT ''火花：总伤害 +N%'' AFTER `nignorePDR`',
  'SELECT 1');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- nallStat（全属性%）
SET @exists := (
  SELECT COUNT(*) FROM information_schema.COLUMNS
  WHERE TABLE_SCHEMA = @db AND TABLE_NAME = 'inventoryequipment' AND COLUMN_NAME = 'nallStat'
);
SET @sql := IF(@exists = 0,
  'ALTER TABLE `inventoryequipment` ADD COLUMN `nallStat` SMALLINT NOT NULL DEFAULT 0 COMMENT ''火花：全属性 +N%'' AFTER `ntotalDamage`',
  'SELECT 1');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- 注：auctionequipment 是拍卖快照表（V1.11.29 定义 19 维不在快照内），
--     本轮不扩快照列；火花装备上架后 19 维不随拍卖迁移，属已知预留项。
