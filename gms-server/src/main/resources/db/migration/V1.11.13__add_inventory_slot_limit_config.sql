-- V1.11.13__add_inventory_slot_limit_config.sql
-- 说明：背包单栏格子扩容上限（Character.canGainSlots）由硬编码 192 改为 game_config 驱动，支持后台 ConfigController 热更新
-- config_value=96 为原生默认最大格数；需要 2 倍背包时把此项改为 192，后台 ConfigService.updateConfig 热更新即时生效
-- 代码侧读不到配置或值为 0 时兜底 96；上限经协议 writeByte 单字节下发（uint8），请勿配置超过 255 的值
INSERT INTO `game_config`(`config_type`, `config_sub_type`, `config_clazz`, `config_code`, `config_value`, `config_desc`, `update_time`)
SELECT 'server', 'Game Mechanics', 'java.lang.Short', 'inventory_slot_limit', '96', '背包单栏格子扩容上限，原生默认最大96，192为2倍，受协议单字节限制勿超255', '2026-11-18 00:00:00'
FROM DUAL
WHERE NOT EXISTS(SELECT 1 FROM `game_config` WHERE `config_code` = 'inventory_slot_limit');

INSERT INTO `lang_resources`(`lang_type`, `lang_base`, `lang_code`, `lang_value`, `lang_extend`)
SELECT 'zh-CN', 'game_config', 'inventory_slot_limit', '背包单栏格子扩容上限（96原生/192双倍，勿超255）', NULL
FROM DUAL
WHERE NOT EXISTS(SELECT 1 FROM `lang_resources` WHERE `lang_type` = 'zh-CN' AND `lang_code` = 'inventory_slot_limit');

INSERT INTO `lang_resources`(`lang_type`, `lang_base`, `lang_code`, `lang_value`, `lang_extend`)
SELECT 'en-US', 'game_config', 'inventory_slot_limit', 'Inventory slot expansion cap (96 default / 192 doubled, max 255)', NULL
FROM DUAL
WHERE NOT EXISTS(SELECT 1 FROM `lang_resources` WHERE `lang_type` = 'en-US' AND `lang_code` = 'inventory_slot_limit');
