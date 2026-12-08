-- 远征 Boss 完整信息管理（2026-12-08）
-- 1) bosslog_daily/weekly 的 bosstype 由 ENUM(5种) 改为 VARCHAR(64)，容纳全部 13 种远征类型
-- 2) 远征事件审计表（进入/退出/超时/失败/击杀）
-- 3) 远征 GM 操作审计表（改次数/重置次数）
-- 注意：MODIFY COLUMN 重复完整列定义但剥离原 PRIMARY KEY（已存在，避免 MySQL 1068）

ALTER TABLE `bosslog_daily` MODIFY COLUMN `bosstype` VARCHAR(64) NOT NULL COMMENT '远征类型名(ExpeditionType.name())，2026-12-08 从ENUM扩为VARCHAR容纳13种';
ALTER TABLE `bosslog_weekly` MODIFY COLUMN `bosstype` VARCHAR(64) NOT NULL COMMENT '远征类型名(ExpeditionType.name())，2026-12-08 从ENUM扩为VARCHAR容纳13种';

-- GameConfig.getValueProp 对 key 做 toLowerCase：历史大写 code 读不到，统一转小写
UPDATE game_config SET config_code = LOWER(config_code) WHERE config_code LIKE 'expedition.daily_limit.%' AND config_code <> LOWER(config_code);

-- 远征事件审计：一次远征中每个成员的关键事件一行
CREATE TABLE IF NOT EXISTS expedition_boss_event_log
(
    id           bigint auto_increment primary key comment '自增id',
    world_id     int          not null comment '大区id',
    channel_id   int          not null comment '频道id,1-based',
    expedition_type varchar(32) not null comment '远征类型名,ExpeditionType.name()',
    character_id int          not null comment '角色id',
    character_name varchar(64) comment '角色名(冗余,便于筛选与审计)',
    event_type   varchar(16)  not null comment '事件: ENTER/EXIT/TIMEOUT/KILL/FAIL/JOIN/LEAVE',
    detail       varchar(512) comment '事件详情(如失败原因/位置),审计追溯用',
    event_at     timestamp    not null default current_timestamp comment '事件发生时间',
    key idx_ebe_type_time (expedition_type, event_at),
    key idx_ebe_char_time (character_id, event_at),
    key idx_ebe_time (event_at)
    ) comment = '远征Boss事件审计表(进入/退出/超时/失败/击杀)';

-- 远征 GM 操作审计
CREATE TABLE IF NOT EXISTS expedition_boss_op_log
(
    id         bigint auto_increment primary key comment '自增id',
    operator   varchar(64)  not null comment '操作者账号(JWT)',
    op_type    varchar(32)  not null comment '操作类型: SET_LIMIT/RESET_USAGE/ADD_USAGE',
    expedition_type varchar(32) comment '目标远征类型,all=全部',
    target_cid int          comment '目标角色id(次数操作),null=不适用',
    detail     varchar(512) comment '操作详情(旧值->新值/增加次数),审计用',
    op_at      timestamp    not null default current_timestamp comment '操作时间',
    key idx_ebo_time (op_at)
    ) comment = '远征Boss GM操作审计表';
