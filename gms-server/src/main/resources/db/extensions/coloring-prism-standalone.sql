-- =====================================================================
-- ColorPrism (item 5782000): 18 tint columns (operator applies ONCE; AI does not execute DDL).
-- The server currently keeps all tint state in-memory (org.gms.server.TintStore) and runs fine
-- WITHOUT this table. Applying it is the first step toward persistence; a follow-up pass can then
-- hydrate TintStore from these columns without changing the 0x372E/0x372F wire protocol.
-- Idempotent: every ADD COLUMN is guarded.
--   inventoryequipment: tint* (body) + tintfx* (effect sprites)  = 6
--   characters:         hair/face/skin tint                       = 9
--   inventoryitems:     efftint* (cash effect items)              = 3
-- NOTE: efftint* is deliberately named differently from tint* — ItemFactory joins
-- inventoryitems and inventoryequipment with SELECT * ... USING(inventoryitemid); two same-named
-- columns in one result set is a hard "Duplicate column name" on the login path.
-- NOTE: column names are PERMANENT once applied (Liquibase checksums), so review before running.
-- =====================================================================
DELIMITER $$
DROP PROCEDURE IF EXISTS _add_colorprism_columns $$
CREATE PROCEDURE _add_colorprism_columns()
BEGIN
    IF NOT EXISTS (SELECT 1 FROM information_schema.COLUMNS WHERE TABLE_SCHEMA=DATABASE() AND TABLE_NAME='inventoryequipment' AND COLUMN_NAME='tinthue') THEN
        ALTER TABLE `inventoryequipment` ADD COLUMN `tinthue` SMALLINT NOT NULL DEFAULT 0, ADD COLUMN `tintchroma` TINYINT NOT NULL DEFAULT 0, ADD COLUMN `tintbright` TINYINT NOT NULL DEFAULT 0, ADD COLUMN `tintfxhue` SMALLINT NOT NULL DEFAULT 0, ADD COLUMN `tintfxchroma` TINYINT NOT NULL DEFAULT 0, ADD COLUMN `tintfxbright` TINYINT NOT NULL DEFAULT 0;
    END IF;
    IF NOT EXISTS (SELECT 1 FROM information_schema.COLUMNS WHERE TABLE_SCHEMA=DATABASE() AND TABLE_NAME='characters' AND COLUMN_NAME='hairtinthue') THEN
        ALTER TABLE `characters` ADD COLUMN `hairtinthue` SMALLINT NOT NULL DEFAULT 0, ADD COLUMN `hairtintchroma` TINYINT NOT NULL DEFAULT 0, ADD COLUMN `hairtintbright` TINYINT NOT NULL DEFAULT 0, ADD COLUMN `facetinthue` SMALLINT NOT NULL DEFAULT 0, ADD COLUMN `facetintchroma` TINYINT NOT NULL DEFAULT 0, ADD COLUMN `facetintbright` TINYINT NOT NULL DEFAULT 0, ADD COLUMN `skintinthue` SMALLINT NOT NULL DEFAULT 0, ADD COLUMN `skintintchroma` TINYINT NOT NULL DEFAULT 0, ADD COLUMN `skintintbright` TINYINT NOT NULL DEFAULT 0;
    END IF;
    IF NOT EXISTS (SELECT 1 FROM information_schema.COLUMNS WHERE TABLE_SCHEMA=DATABASE() AND TABLE_NAME='inventoryitems' AND COLUMN_NAME='efftinthue') THEN
        ALTER TABLE `inventoryitems` ADD COLUMN `efftinthue` SMALLINT NOT NULL DEFAULT 0, ADD COLUMN `efftintchroma` TINYINT NOT NULL DEFAULT 0, ADD COLUMN `efftintbright` TINYINT NOT NULL DEFAULT 0;
    END IF;
END $$
CALL _add_colorprism_columns() $$
DROP PROCEDURE IF EXISTS _add_colorprism_columns $$
DELIMITER ;
