-- ============================================================
-- 2026-11-12 装备槽位扩展 ⑤ 套装系统（s9 分支）
-- 参考：E:\project\BeiDou-Server（xy 分支）V1.11.10__set_item.sql
--       + E:\MXD\扩展改动\套装系统\README.md
--
-- 设计取舍：s9 没有 xy 的 combat.stat.CombatStatProfile /
-- SetBonusStatProvider / ExtendedEquipRegistry 框架，不整包移植那 17 个 Java 类。
-- 本表只做「套装花名册 + DB 覆盖」的数据权威；战斗加成由客户端
-- Player::recalc_stats() 按已穿戴件数本地结算，服务端通过 0x175/0x176/0x17A
-- 下发最终伤害%/展示文案/技能 +N 供 UI 与预览一致。
-- ============================================================
CREATE TABLE IF NOT EXISTS `xy_set_item` (
    `id` BIGINT NOT NULL AUTO_INCREMENT,
    `set_id` INT NOT NULL,
    `set_name` VARCHAR(255) DEFAULT NULL,
    `complete_count` INT NOT NULL DEFAULT 0,
    `item_ids` VARCHAR(1024) DEFAULT NULL,
    `enabled` INT NOT NULL DEFAULT 1,
    `sort_order` INT NOT NULL DEFAULT 0,
    `remark` VARCHAR(255) DEFAULT NULL,
    `tiers_json` LONGTEXT DEFAULT NULL,
    `create_time` DATETIME DEFAULT CURRENT_TIMESTAMP,
    `update_time` DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (`id`),
    UNIQUE KEY `uq_xy_set_item_set_id` (`set_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
