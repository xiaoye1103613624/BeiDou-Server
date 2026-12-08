-- 组队副本(PQ)完整信息管理（2026-12-08）
-- 1) pq_config：每种PQ的每日进入次数配置（默认0=不限，热更）
-- 2) pq_visit_log：进入/完成审计
-- 3) pq_reward_config：副本Boss掉落道具配置（可管理）
-- MySQL 8，全部列带 COMMENT；DDL 不涉及删改已有表。

CREATE TABLE IF NOT EXISTS pq_config
(
    id           bigint auto_increment primary key comment '自增id',
    pq_type      varchar(32)  not null comment 'PQ类型枚举名(如 CWKPQ/SHOWA/ARIANT/CPQ/MONSTER_CARNIVAL/PYRAMID)',
    daily_limit  int          not null default 0 comment '每日可进入次数，0=不限(默认，行为不变)',
    enabled      tinyint      not null default 1 comment '是否启用该PQ管理，1=启用 0=禁用',
    remark       varchar(256) comment '备注',
    unique key uk_pq_type (pq_type)
    ) comment = '组队副本每日进入次数配置表';

CREATE TABLE IF NOT EXISTS pq_visit_log
(
    id           bigint auto_increment primary key comment '自增id',
    world_id     int          not null comment '大区id',
    channel_id   int          not null comment '频道id,1-based',
    pq_type      varchar(32)  not null comment 'PQ类型枚举名',
    character_id int          not null comment '角色id',
    character_name varchar(64) comment '角色名(冗余,便于筛选)',
    event_type   varchar(16)  not null comment '事件: ENTER进入/COMPLETE完成/EXIT退出/FAIL失败',
    duration_ms  bigint       not null default 0 comment '本次耗时毫秒(完成事件时=完成-进入)，0=未知',
    detail       varchar(512) comment '事件详情(如副本名/结果),审计追溯用',
    event_at     timestamp    not null default current_timestamp comment '事件发生时间',
    key idx_pqv_type_time (pq_type, event_at),
    key idx_pqv_char_time (character_id, event_at),
    key idx_pqv_time (event_at)
    ) comment = '组队副本进入/完成审计表';

CREATE TABLE IF NOT EXISTS pq_reward_config
(
    id           bigint auto_increment primary key comment '自增id',
    pq_type      varchar(32)  not null comment 'PQ类型枚举名',
    boss_mob_id  int          comment '该PQ的Boss mobId，NULL=无Boss(如纯解谜PQ)',
    item_id      int          not null comment '掉落道具id',
    item_name    varchar(128) comment '道具名(冗余展示，来自ItemInformationProvider)',
    quantity     int          not null default 1 comment '掉落数量',
    probability  decimal(6,3) not null default 100.000 comment '掉落概率百分比(0-100，100=必掉)',
    remark       varchar(256) comment '备注',
    key idx_pqr_type (pq_type)
    ) comment = '组队副本Boss掉落道具配置表';
