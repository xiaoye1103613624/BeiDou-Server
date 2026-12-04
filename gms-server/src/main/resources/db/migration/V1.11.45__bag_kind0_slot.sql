-- 收纳背包 kind0 装备栏开格（2026-12-04）
--
-- 用户已拍板：扎昆头盔（itemid 1002357，角色背包 type=1 position=0/1，共 2 件）
-- 存入收纳背包「装备」栏 kind=0。
--
-- DB 现状（2026-12-04 dbx 直查 beidou 库）：
--   SELECT characterid, kind, slotLimit FROM storage_bag_slot;
--   → 仅 (1, 4, 10)，kind=0 无行 → 快照落地时装备栏 slotLimit 无法确定为 5 格。
--
-- 语义：补种 kind0 一行，slotLimit=5（与每类默认一排 5 格口径一致）。
-- 幂等：INSERT IGNORE，主键 (characterid, kind) 冲突时静默跳过，
--       不覆盖玩家后续通过 EXPAND 扩大的值。
-- 客户端无需改：accepts 已按类型 head==1 → kind0（服务端 StorageBag 判定）。
--
-- ⚠️ AI 只写脚本，不执行 DML；请运维在维护窗口手动执行一次。
INSERT IGNORE INTO `storage_bag_slot` (`characterid`, `kind`, `slotLimit`)
VALUES (1, 0, 5);
