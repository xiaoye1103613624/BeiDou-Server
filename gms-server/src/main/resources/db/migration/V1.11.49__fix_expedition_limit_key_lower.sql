-- 修正远征次数配置 code 大小写（GameConfig.getValueProp 对 key 做 toLowerCase，大写读不到）
-- 2026-12-08：V1.11.48 首次写入用了大写 expidition.daily_limit.ZAKUM，导致 getTypes 读不到新值
UPDATE game_config SET config_code = LOWER(config_code)
WHERE config_code LIKE 'expedition.daily_limit.%' AND config_code <> LOWER(config_code);

-- 初始化 13 种远征次数配置（默认沿用原 5 种限制值，其余 0=不限）
INSERT INTO game_config (config_type, config_sub_type, config_clazz, config_code, config_value, config_desc)
SELECT 'server', 'Game Mechanics', 'java.lang.Integer', CONCAT('expedition.daily_limit.', LOWER(c.code), '', ''), CAST(c.val AS CHAR), '远征每日次数(0=不限)'
FROM (
  SELECT 'BALROG_EASY' AS code, 0 AS val UNION ALL SELECT 'BALROG_NORMAL',0 UNION ALL SELECT 'SCARGA',1
  UNION ALL SELECT 'SHOWA',0 UNION ALL SELECT 'ZAKUM',2 UNION ALL SELECT 'HORNTAIL',2
  UNION ALL SELECT 'CHAOS_ZAKUM',0 UNION ALL SELECT 'CHAOS_HORNTAIL',0 UNION ALL SELECT 'ARIANT',0
  UNION ALL SELECT 'ARIANT1',0 UNION ALL SELECT 'ARIANT2',0 UNION ALL SELECT 'PINKBEAN',1
  UNION ALL SELECT 'CWKPQ',0
) c
WHERE NOT EXISTS (SELECT 1 FROM game_config g WHERE g.config_code = CONCAT('expedition.daily_limit.', LOWER(c.code)));
