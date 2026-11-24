-- 客户端 Data 路径归入 Client 子类（管理端路由已在 gms-ui 静态注册，无需 sys_admin_menu）

UPDATE `game_config`
SET `config_sub_type` = 'Client',
    `config_desc`     = '客户端 Data 根目录（窗口商城等客户端操作共用；空=跳过）',
    `update_time`     = NOW()
WHERE `config_code` = 'window_cashshop_client_data_path';

INSERT INTO `game_config`
(`config_type`, `config_sub_type`, `config_clazz`, `config_code`, `config_value`, `config_desc`, `update_time`)
SELECT 'server', 'Client', 'java.lang.String', 'window_cashshop_client_data_path', '',
       '客户端 Data 根目录（窗口商城等客户端操作共用；空=跳过）', NOW()
WHERE NOT EXISTS (
    SELECT 1 FROM `game_config` WHERE `config_code` = 'window_cashshop_client_data_path'
);
