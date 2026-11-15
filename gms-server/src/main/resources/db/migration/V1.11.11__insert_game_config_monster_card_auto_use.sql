-- V1.11.11__insert_game_config_monster_card_auto_use.sql
-- 说明：服务端 #3 开关 monster_card_auto_use 落盘，使后台 ConfigController 可见可改
-- 代码默认值为 true（维持原自动消耗行为）；此处显式登记，运营可在后台关闭
INSERT INTO `game_config`(`config_type`, `config_sub_type`, `config_clazz`, `config_code`, `config_value`, `config_desc`, `update_time`)
SELECT 'server', 'Game Mechanics', 'java.lang.Boolean', 'monster_card_auto_use', 'true', 'monster_card_auto_use', '2026-11-15 00:00:00'
FROM DUAL
WHERE NOT EXISTS(SELECT 1 FROM `game_config` WHERE `config_code` = 'monster_card_auto_use');

INSERT INTO `lang_resources`(`lang_type`, `lang_base`, `lang_code`, `lang_value`, `lang_extend`)
SELECT 'zh-CN', 'game_config', 'monster_card_auto_use', '是否自动消耗怪物卡牌', NULL
FROM DUAL
WHERE NOT EXISTS(SELECT 1 FROM `lang_resources` WHERE `lang_type` = 'zh-CN' AND `lang_code` = 'monster_card_auto_use');

INSERT INTO `lang_resources`(`lang_type`, `lang_base`, `lang_code`, `lang_value`, `lang_extend`)
SELECT 'en-US', 'game_config', 'monster_card_auto_use', 'Whether to auto-consume monster cards', NULL
FROM DUAL
WHERE NOT EXISTS(SELECT 1 FROM `lang_resources` WHERE `lang_type` = 'en-US' AND `lang_code` = 'monster_card_auto_use');
