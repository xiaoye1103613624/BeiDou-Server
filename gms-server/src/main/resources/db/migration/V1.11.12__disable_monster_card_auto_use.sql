-- V1.11.12__disable_monster_card_auto_use.sql
-- 说明：#1 卡片/礼包拾取与道具一致——默认进背包按 stack 堆叠、超出拆另槽。
-- 背景：monster_card_auto_use 默认 true 会让 238 怪物卡走 Character.applyConsumeOnPickup
--       自动入图鉴并 return true，绕过 InventoryManipulator.addFromDrop，
--       卡片因此不进背包、不按 slotMax 堆叠。按用户口径（和道具一致）将默认值翻为 false，
--       使卡片拾取回到道具同一条 addFromDrop 堆叠路径（无自定义 slotMax 用全局上限、超出拆槽）。
-- 注意：#3 图鉴开关机制保留，后台 ConfigController 仍可按需切回 true；此处只纠正默认值。
-- 注意：game_config.config_code 无唯一约束（仅 id 主键），故不能用 ON DUPLICATE KEY UPDATE，
--       采用 UPDATE 覆盖已有行 + INSERT ... WHERE NOT EXISTS 兜底全新库，两条顺序执行。

-- ① 覆盖已有行（老库 V1.11.11 已插入 true）
UPDATE `game_config`
SET `config_value` = 'false', `update_time` = '2026-11-15 00:00:00'
WHERE `config_code` = 'monster_card_auto_use';

-- ② 兜底全新库（尚无该 key 时，直接以 false 登记，避免代码默认 true 生效）
INSERT INTO `game_config`(`config_type`, `config_sub_type`, `config_clazz`, `config_code`, `config_value`, `config_desc`, `update_time`)
SELECT 'server', 'Game Mechanics', 'java.lang.Boolean', 'monster_card_auto_use', 'false', 'monster_card_auto_use', '2026-11-15 00:00:00'
FROM DUAL
WHERE NOT EXISTS(SELECT 1 FROM `game_config` WHERE `config_code` = 'monster_card_auto_use');

-- ③ i18n 描述（是否自动消耗怪物卡牌）语义仍准确，保持不变，无需 UPDATE。
