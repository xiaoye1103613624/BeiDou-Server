-- V1.11.28 — 潜能 5 槽扩 6 槽 + 197 独立品级字段，对齐 197 TMS280 的 Equip 模型
-- （197 src/client/inventory/Equip.java:56-61 六槽 + :877 getState() 独立品级）。
-- 当前端 5 槽（potential1..3 + bonusPotential1..2）+ 无独立品级（客户端从 p1 id 分段推）；
-- 本迁移新增：bonusPotential3（第6槽）+ potState/addState（主/附加潜能品级）。
-- 数据兼容：旧 id 值域 1..50 落在新 197 option id 值域 1..750 内，语义按 197 ItemOption.img
-- 重新解释；potState/addState 默认 0 时客户端回退到旧 id 分段推品级，平滑过渡。
ALTER TABLE inventoryequipment
    ADD COLUMN bonusPotential3 INT NOT NULL DEFAULT 0 COMMENT '附加(bonus)潜能 3：197 option id（1..750），0=无' AFTER bonusPotential2,
    ADD COLUMN potState TINYINT NOT NULL DEFAULT 0 COMMENT '197 主潜能品级 state：0=回退旧id分段 / 1..4 普通 / 17..20' AFTER bonusPotential3,
    ADD COLUMN addState TINYINT NOT NULL DEFAULT 0 COMMENT '197 附加潜能品级 state：0=回退旧id分段 / 17..20' AFTER potState;
