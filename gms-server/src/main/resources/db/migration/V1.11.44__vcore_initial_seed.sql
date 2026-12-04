-- ============================================================================
-- V1.11.44 — 核心强化+5：初始 V 核心 seed（业务数据，不建表）
--
-- 背景（证据链）：
--   · ALLFOUR-DEPLOY-2026-12-01.md:12  核心+5 在 Player::get_skilllevel 叠加
--     VCoreState bonus；192 导入 400001xxx 强化技能到 live 40000.img。
--   · 客户端 IO/UITypes/VCoreState.h:68-79 get_skill_level_bonus 按核心
--     skill1/2/3 命中「玩家技能 id」取核心 level 当加成量（核心+5 → 25 变 30）。
--   · s9 审计 s9-fifthjob-audit-2026-11-26.md:17 登录无 VCORE_LIST 下发，列表恒空。
--   · dbx 实测 beidou：vcores 原仅 1 行 = skill1=400001000/level=1（强化技段，
--     匹配不上玩家主动技 400011004/047/054/068）→ bonus 恒 0。
--
-- 本脚本只补「玩家已学五转主动技」对应的加成核心，不重复建表（DDL 沿用
-- V1.11.32__vcore.sql 的 vcores / vmatrixslots / vcorefragments 三表）。
-- 幂等：派生表 LEFT JOIN vcores 过滤已覆盖技能，重复执行不重复插、不覆盖
-- 玩家已强化的 level。派生表写法规避 MySQL「不能在 INSERT 的 FROM 子查询里
-- 直接引用目标表 vcores」的限制。
--
-- vcoreid 用 skillId 本身作正整数占位（本端简化加成核心；客户端只用
-- skill1/level 做加成匹配，不校验 197 getType()=vcoreid/10000000-1 语义）。
-- level=5 = 加成量（非 197 的 0-25 核心经验等级轴），slot=2=已激活，
-- index=-1=未放入栏位，dateexpire=-1=永久，lock=0。
-- ============================================================================

INSERT INTO `vcores`
    (`characterid`, `vcoreid`, `skill1`, `skill2`, `skill3`,
     `level`, `exp`, `dateexpire`, `slot`, `idx`, `lock`)
SELECT s.`characterid`, s.`skillid`, s.`skillid`, 0, 0, 5, 0, -1, 2, -1, 0
FROM (
    SELECT 1 AS `characterid`, 400011004 AS `skillid`
    UNION ALL SELECT 1, 400011047
    UNION ALL SELECT 1, 400011054
    UNION ALL SELECT 1, 400011068
) s
JOIN `skills` k
  ON k.`characterid` = s.`characterid` AND k.`skillid` = s.`skillid` AND k.`skilllevel` > 0
LEFT JOIN `vcores` v
  ON v.`characterid` = s.`characterid`
 AND (v.`skill1` = s.`skillid` OR v.`skill2` = s.`skillid` OR v.`skill3` = s.`skillid`)
WHERE v.`id` IS NULL;

-- 说明：本脚本按约束「业务 SQL 走 migration 脚本、不执行 DDL/DML」只落文件。
-- 真机生效依赖两条路径（二者取其一即可，代码侧已自动兜底）：
--   1) 部署时 Flyway 执行本脚本，DB 直接具备 4 枚 level=5 核心；
--   2) 不执行本脚本也没关系——PlayerLoggedinHandler 登录时调用
--      VCoreService.ensureInitialCores 从 Character 已学技能幂等补齐并下发 0x3771。
