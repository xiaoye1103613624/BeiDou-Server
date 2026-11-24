-- V1.11.14__chinese_game_config_desc.sql
-- 说明：将 game_config.config_desc 统一为中文注释（国际化文案仍由 lang_resources 维护，本脚本不改动 lang_resources）
-- 数据源：lang_resources 中 lang_type='zh-CN' 且 lang_base='game_config' 的中文描述
-- 背景：历史初始化/增量脚本把 config_desc 写成 config_code（英文）或"中文(English)"混合格式，本脚本按 config_code 回填纯中文
-- 幂等：只覆盖存在中文翻译的记录；重复的中文值再次执行结果一致；无中文翻译的条目保持原样
UPDATE `game_config` g
JOIN `lang_resources` l
  ON l.`lang_type` = 'zh-CN'
 AND l.`lang_base` = 'game_config'
 AND l.`lang_code` = g.`config_code`
SET g.`config_desc` = l.`lang_value`
WHERE g.`config_desc` <> l.`lang_value`;
