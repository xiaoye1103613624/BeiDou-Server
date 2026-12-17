-- =====================================================================
-- V1.11.72 七彩棱镜 tint 列（收编自 db/extensions/coloring-prism-standalone.sql）
--
-- 说明：与 V1.11.69 的 coloring_prism_dye 表是两套并存染色方案：
--       本脚本给装备/角色/现金特效道具加 tint* 列（TintStore 方案，0x372E/0x372F）；
--       V1.11.69 是七彩棱镜 dye 明细表（ColoringPrismStorage 方案）。
--       两者缺一不可，均纳入 Flyway 自动执行。
-- 幂等：每列 ADD COLUMN 前用 information_schema 判重（存储过程守卫）。
-- 命名：efftint* 刻意区别于 tint* —— ItemFactory 用 SELECT * ... USING(inventoryitemid)
--       联表，同名列会导致登录路径 "Duplicate column name"。
-- 注意：列名一旦应用即永久（Liquibase checksum 语义），不要随意改列名。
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
