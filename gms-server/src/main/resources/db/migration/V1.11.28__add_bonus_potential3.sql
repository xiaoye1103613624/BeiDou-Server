-- V1.11.28 — 潜能 5 槽扩 6 槽 + 197 独立品级字段，对齐 197 TMS280 的 Equip 模型
-- （197 src/client/inventory/Equip.java:56-61 六槽 + :877 getState() 独立品级）。
-- 数据兼容：旧 id 值域 1..50 落在新 197 option id 值域 1..750 内，语义按 197 ItemOption.img
-- 重新解释；potState/addState 默认 0 时客户端回退到旧 id 分段推品级，平滑过渡。
--
-- 2026-11-25 修复：本会话曾手工 ALTER 加过这三列，Flyway 记录 V1.11.28 为 failed(success=0)，
-- 重启重试→Duplicate column name 'bonusPotential3'。沿用 V1.11.15 的幂等写法
-- （information_schema + PREPARE/EXECUTE/DEALLOCATE，不用 DELIMITER/存储过程），
-- 列已存在则跳过、不存在才 ADD，保证无论手工加过与否都能通过。

SET @db := DATABASE();

SET @exists := (
  SELECT COUNT(*) FROM information_schema.COLUMNS
  WHERE TABLE_SCHEMA = @db AND TABLE_NAME = 'inventoryequipment' AND COLUMN_NAME = 'bonusPotential3'
);
SET @sql := IF(@exists = 0,
  'ALTER TABLE `inventoryequipment` ADD COLUMN `bonusPotential3` INT NOT NULL DEFAULT 0 COMMENT ''附加bonus潜能3：197 option id(1..750)，0=无'' AFTER `bonusPotential2`',
  'SELECT 1');
PREPARE stmt FROM @sql;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

SET @exists := (
  SELECT COUNT(*) FROM information_schema.COLUMNS
  WHERE TABLE_SCHEMA = @db AND TABLE_NAME = 'inventoryequipment' AND COLUMN_NAME = 'potState'
);
SET @sql := IF(@exists = 0,
  'ALTER TABLE `inventoryequipment` ADD COLUMN `potState` TINYINT NOT NULL DEFAULT 0 COMMENT ''197主潜能品级state：0回退旧id分段/1..4普通/17..20'' AFTER `bonusPotential3`',
  'SELECT 1');
PREPARE stmt FROM @sql;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

SET @exists := (
  SELECT COUNT(*) FROM information_schema.COLUMNS
  WHERE TABLE_SCHEMA = @db AND TABLE_NAME = 'inventoryequipment' AND COLUMN_NAME = 'addState'
);
SET @sql := IF(@exists = 0,
  'ALTER TABLE `inventoryequipment` ADD COLUMN `addState` TINYINT NOT NULL DEFAULT 0 COMMENT ''197附加潜能品级state：0回退旧id分段/17..20'' AFTER `potState`',
  'SELECT 1');
PREPARE stmt FROM @sql;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;
