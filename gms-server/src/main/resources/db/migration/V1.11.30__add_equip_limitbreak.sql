-- V1.11.30 — 武器级突破上限字段（方案 C 混合，2026-11-25）
-- 对齐 197 TMS280 src/client/inventory/Equip.java:68-71：
--   long limitBreak; String addLimitInfo; long addLimitPoint; int addLimitNum;
-- 本端取数值三列，不取 addLimitInfo（纯展示串，客户端 tooltip 由数值现算）。
-- 数据兼容：DEFAULT 0 = 无突破属性，旧装备读出 0 → tooltip 不显示、上限不受影响。
--
-- 幂等（2026-11-25 修正）：live 库此前已由 dbx 手工加过这三列，Flyway 再次
--   ADD COLUMN 报 "Duplicate column name 'limitBreak'" 导致启动失败。
--   按 V1.11.15 既有模式改用 information_schema 守卫：列存在则跳过，不存在才 ALTER。
--   这样「手工加过」与「全新库」两种状态都能通过。
SET @db := DATABASE();

-- inventoryequipment.limitBreak
SET @exists := (
  SELECT COUNT(*) FROM information_schema.COLUMNS
  WHERE TABLE_SCHEMA = @db AND TABLE_NAME = 'inventoryequipment' AND COLUMN_NAME = 'limitBreak'
);
SET @sql := IF(@exists = 0,
  'ALTER TABLE `inventoryequipment` ADD COLUMN `limitBreak` BIGINT NOT NULL DEFAULT 0 COMMENT ''197 武器突破上限：突破卷累计值，0=无'' AFTER `addState`',
  'SELECT 1');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- inventoryequipment.addLimitPoint
SET @exists := (
  SELECT COUNT(*) FROM information_schema.COLUMNS
  WHERE TABLE_SCHEMA = @db AND TABLE_NAME = 'inventoryequipment' AND COLUMN_NAME = 'addLimitPoint'
);
SET @sql := IF(@exists = 0,
  'ALTER TABLE `inventoryequipment` ADD COLUMN `addLimitPoint` BIGINT NOT NULL DEFAULT 0 COMMENT ''197 极限突破石一次性加成值，0=无'' AFTER `limitBreak`',
  'SELECT 1');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- inventoryequipment.addLimitNum
SET @exists := (
  SELECT COUNT(*) FROM information_schema.COLUMNS
  WHERE TABLE_SCHEMA = @db AND TABLE_NAME = 'inventoryequipment' AND COLUMN_NAME = 'addLimitNum'
);
SET @sql := IF(@exists = 0,
  'ALTER TABLE `inventoryequipment` ADD COLUMN `addLimitNum` INT NOT NULL DEFAULT 0 COMMENT ''197 极限突破石使用标记：0=未用 / 1=已用'' AFTER `addLimitPoint`',
  'SELECT 1');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- 拍卖装备快照表同步 3 列（V1.11.29 已建表；列已存在则跳过，同样幂等）
SET @exists := (
  SELECT COUNT(*) FROM information_schema.COLUMNS
  WHERE TABLE_SCHEMA = @db AND TABLE_NAME = 'auctionequipment' AND COLUMN_NAME = 'limitbreak'
);
SET @sql := IF(@exists = 0,
  'ALTER TABLE `auctionequipment` ADD COLUMN `limitbreak` BIGINT NOT NULL DEFAULT 0 COMMENT ''197 武器突破上限：突破卷累计''',
  'SELECT 1');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @exists := (
  SELECT COUNT(*) FROM information_schema.COLUMNS
  WHERE TABLE_SCHEMA = @db AND TABLE_NAME = 'auctionequipment' AND COLUMN_NAME = 'addlimitpoint'
);
SET @sql := IF(@exists = 0,
  'ALTER TABLE `auctionequipment` ADD COLUMN `addlimitpoint` BIGINT NOT NULL DEFAULT 0 COMMENT ''197 极限突破石一次性加成''',
  'SELECT 1');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @exists := (
  SELECT COUNT(*) FROM information_schema.COLUMNS
  WHERE TABLE_SCHEMA = @db AND TABLE_NAME = 'auctionequipment' AND COLUMN_NAME = 'addlimitnum'
);
SET @sql := IF(@exists = 0,
  'ALTER TABLE `auctionequipment` ADD COLUMN `addlimitnum` INT NOT NULL DEFAULT 0 COMMENT ''197 极限突破石使用标记 0/1''',
  'SELECT 1');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;
