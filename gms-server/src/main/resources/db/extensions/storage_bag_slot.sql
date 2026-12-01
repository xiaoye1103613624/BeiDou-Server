-- =====================================================================
-- 收纳背包「独立槽位上限」持久化表（2026-12-01 功能扩展）
--
-- ⚠️ 已授权 DML：用户已明确授权本次功能的 DDL/DML（INSERT/UPDATE/CREATE）。
--    本脚本由 AI 生成，但 AI 自己【不执行】任何 DDL/DML —— 请运维手动执行一次。
--    服务端 StorageBagSlotDAO 在表缺失时降级为默认 slotLimit=5 并 WARN，
--    不阻塞角色加载；本脚本执行后自动开始持久化。
--
-- 语义：每角色、每标签（kind 0..4 = 装备/消耗/设置/其他/特殊）独立 slotLimit，
--       默认 5 格（一排 5 格），与主背包 slotLimit 彻底解耦；每次扩充 +5 格。
-- 幂等：CREATE TABLE IF NOT EXISTS；不触碰 characters / inventoryitems 等既有表。
-- =====================================================================
CREATE TABLE IF NOT EXISTS `storage_bag_slot` (
  `characterid` INT NOT NULL COMMENT '角色ID；与 characters.characterid 对应，但不修改 characters 表',
  `kind`        TINYINT NOT NULL COMMENT '标签：0装备 1消耗 2设置 3其他 4特殊(cash)',
  `slotLimit`   INT NOT NULL DEFAULT 5 COMMENT '独立槽位上限，默认5(一排5格)；每次EXPAND +5；硬顶见 GameConfig inventory_slot_limit(缺省96)',
  PRIMARY KEY (`characterid`, `kind`)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT = '收纳背包每角色每标签独立槽位上限（2026-12-01）';
