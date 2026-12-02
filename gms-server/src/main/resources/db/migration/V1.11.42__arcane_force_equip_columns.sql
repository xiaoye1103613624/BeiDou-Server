-- ============================================================================
-- V1.11.42 — 神秘/奥术符文【装备实例级】状态字段（arcLevel/arcExp/autLevel/autExp）
--            （PLAN-FULL-FORCE §5.4 / §6；业务 SQL 走 migration，Flyway 随部署执行）
--
-- 背景：197 TMS280 的 ARC/AUT 是穿在身上的符文装备实例自带 level/exp
--       （Equip.getArcLevel/getArcExp/getAutLevel/getAutExp，Equip.java:87-92/1999-2040），
--       升级＝扣 EXP/金币 + 消耗同 ID 符文，属性由 recalcArcStat/recalcAutStat 按职业重算。
--       本端 s9 此前 Equip.java 无这些字段（grep 0 命中，PLAN-FULL-FORCE §5.4 前置动作确认），
--       本 migration 为存档层补列，配合 Equip.java + ItemFactory.java 完成装备实例级持久化。
--
-- 依赖：inventoryequipment 已存在（V1.11.35 之前各版本已建，含潜在/火花/突破列）。
-- 口径：本脚本由 Flyway 管理，Agent 只生成不执行（DDL/DML 须 explicit 授权，见门禁17）；
--       测试数据由 lead 用 dbx 改（SQL 摘要脱敏归档 evidence）。
-- 零回归：仅 ADD COLUMN 且均带 DEFAULT 0 —— 已有装备行读出 0，
--       对应 Equip 基本类型字段默认值 0 ⇒ 普通装备/老存档不触发任何符文加成与重算。
-- ============================================================================

-- ----------------------------------------------------------------------------
-- 1) inventoryequipment 扩列：符文装备实例级等级与 EXP
--    - arcLevel/arcExp ：Arcane Force 符文（1712000-06，满级 20）。
--    - autLevel/autExp ：Authentic/Grand Authentic 符文（1713000-05 / 1714000-01，满级 11）。
--    - 4 列顺序与 ItemFactory.INSERT_INVENTORY_EQUIPMENT 列清单、
--      setEquipInsertParams 占位符 39-42、loadEquipFromResultSet 读取顺序严格一致。
-- ----------------------------------------------------------------------------
ALTER TABLE `inventoryequipment`
  ADD COLUMN `arcLevel` INT NOT NULL DEFAULT 0 COMMENT 'ARC符文等级（1712000-06，满级20；0=普通装备/无符文）',
  ADD COLUMN `arcExp`   INT NOT NULL DEFAULT 0 COMMENT 'ARC符文当前EXP（融合/喂符文累积，升级扣减）',
  ADD COLUMN `autLevel` INT NOT NULL DEFAULT 0 COMMENT 'AUT/Grand符文等级（1713xxx/1714xxx，满级11；0=无符文）',
  ADD COLUMN `autExp`   INT NOT NULL DEFAULT 0 COMMENT 'AUT/Grand符文当前EXP（融合/喂符文累积，升级扣减）';
