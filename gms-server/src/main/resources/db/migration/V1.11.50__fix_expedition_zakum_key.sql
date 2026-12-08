-- 精确修复 expedition.daily_limit.ZAKUM（大写）→ expedition.daily_limit.zakum（小写）
-- 背景：MySQL 默认大小写不敏感 collation 使 V1.11.49 的 LOWER+NOT EXISTS 判断把大写行当成已存在，
--       小写 zakum 行始终未创建；GameConfig 读取用 toLowerCase 命中不到大写行 → 次数配置读不到。
UPDATE game_config SET config_code = 'expedition.daily_limit.zakum'
WHERE config_code = 'expedition.daily_limit.ZAKUM';

-- 若仍无小写 zakum 行则补一条（value 沿用此前设置的 3）
INSERT INTO game_config (config_type, config_sub_type, config_clazz, config_code, config_value, config_desc)
SELECT 'server', 'Game Mechanics', 'java.lang.Integer', 'expedition.daily_limit.zakum', '3', '远征每日次数(0=不限)'
WHERE NOT EXISTS (SELECT 1 FROM game_config WHERE config_code = 'expedition.daily_limit.zakum');

-- 保险：把其余可能残留的大写 code 全转小写（BINARY 比较避免 collation 误判）
UPDATE game_config SET config_code = LOWER(config_code)
WHERE BINARY config_code LIKE BINARY 'expedition.daily_limit.%'
  AND BINARY config_code <> BINARY LOWER(config_code);
