-- ============================================================================
-- V1.11.41 — 神秘/奥术之力等级 + 神秘徽章宝珠栏 6 槽解锁状态
--            （PLAN-ARCANE §5.1 / §6.5：业务 SQL 走 migration，Flyway 随部署执行）
--
-- 版本说明：原定 V1.11.40 已被 V1.11.40__guildskills_activator.sql 占用，
--           Flyway 重复版本号会启动失败，故顺延为 V1.11.41（已确认末位占用到 1.11.40）。
--
-- 依赖：V1.11.33__arcane_force.sql 已建 character_force(characterid, arcaneForce, authenticForce)
-- 背景：官方 192 无神秘徽章系统，本端 70-75 六格为自定义扩展；按参考图 200 级 +
--       官方 ArcEquip 机制设计门槛（非照搬原生）。
-- 口径：本脚本由 Flyway 管理，Agent 只生成不执行；测试数据由 lead 用 dbx 改。
-- 零回归：仅 ADD COLUMN（带 DEFAULT），兼容已有 character_force 行；原两列不动。
-- ============================================================================

-- ----------------------------------------------------------------------------
-- 1) character_force 扩列：等级（升级次数）+ 6 槽解锁位掩码 + 解锁进度 + 门控等级
--    - arcaneLevel/authenticLevel：升级次数，与 ArcaneForceService 内存 level 对齐。
--    - mysticUnlockMask：bit0..bit5 对应槽 1..6（wire 70..75），0=锁 1=解锁。
--    - mysticProgress：解锁进度（对应客户端 guage 逐格填充）。
--    - mysticLevelGate：门槛等级快照（默认 200；改为 0 可关闭门控，便于运营回滚）。
-- ----------------------------------------------------------------------------
ALTER TABLE `character_force`
  ADD COLUMN `arcaneLevel`     INT NOT NULL DEFAULT 0 COMMENT '神秘之力等级（升级次数）',
  ADD COLUMN `authenticLevel`  INT NOT NULL DEFAULT 0 COMMENT '奥术之力等级（升级次数）',
  ADD COLUMN `mysticUnlockMask` INT NOT NULL DEFAULT 0 COMMENT '神秘徽章6槽解锁位掩码 bit0..5=槽1..6(wire70..75)，0锁1解锁',
  ADD COLUMN `mysticProgress`  INT NOT NULL DEFAULT 0 COMMENT '神秘徽章解锁进度（对应客户端 guage）',
  ADD COLUMN `mysticLevelGate` INT NOT NULL DEFAULT 200 COMMENT '神秘徽章门槛等级快照（默认200；0=关闭门控，运营回滚用）';
