-- ============================================================
-- 融合外观（anvil）：装备上标记视觉替换用的皮肤 itemId（0=无）。
-- 属性/真实 itemId 不变；服务端广播外观时把 base 换成 skin id。
-- 与客户端 addCharEquips 视觉替换对齐（不追加装备块尾部字段，避免复合包错位）。
-- ============================================================
ALTER TABLE `inventoryequipment`
  ADD COLUMN `anvilItemId` INT(11) NOT NULL DEFAULT 0 COMMENT '融合外观皮肤itemId(0=无,视觉替换用)' AFTER `ringid`;
