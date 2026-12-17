-- =====================================================================
-- V1.11.71 收纳背包每角色每标签独立槽位上限表
--          （收编建表部分自 db/extensions/storage_bag_slot.sql）
--
-- 说明：V1.11.45__bag_kind0_slot.sql 只是对本表的 INSERT IGNORE 补种数据，
--       建表 DDL 一直只在 db/extensions 手工脚本，未纳入 Flyway。
--       本迁移补齐建表；数据补种仍由 V1.11.45 负责（版本更早，先建表后补数据顺序正确）。
-- 语义：kind 0..4 = 装备/消耗/设置/其他/特殊(cash)，默认 5 格，每次 EXPAND +5。
-- 幂等：CREATE TABLE IF NOT EXISTS；不触碰 characters/inventoryitems 等既有表。
-- =====================================================================
CREATE TABLE IF NOT EXISTS `storage_bag_slot` (
  `characterid` INT  NOT NULL COMMENT '角色ID；与 characters.characterid 对应，但不修改 characters 表',
  `kind`        TINYINT NOT NULL COMMENT '标签：0装备 1消耗 2设置 3其他 4特殊(cash)',
  `slotLimit`   INT  NOT NULL DEFAULT 5 COMMENT '独立槽位上限，默认5(一排5格)；每次EXPAND +5；硬顶 GameConfig inventory_slot_limit(缺省96)',
  PRIMARY KEY (`characterid`, `kind`)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT = '收纳背包每角色每标签独立槽位上限';
