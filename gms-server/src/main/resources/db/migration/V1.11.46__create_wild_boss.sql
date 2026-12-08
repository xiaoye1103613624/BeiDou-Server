-- 野外 Boss 服务端统一管理（WildBossManager）运行时数据表
-- 背景：21 个可直接走到的野外 boss 从 AreaBoss*.js 迁移到服务端 WildBossManager 统一调度。
-- 说明：Boss 定义（mobId/mapId/间隔）写在 Java 常量 WildBossDefinitions，重启生效，不建定义表。
--      本脚本只建运行时状态、击杀流水、管理操作审计三张表。
-- 影响：仅新增表，不改存量数据；回滚时可直接 drop，Java 侧 use_wild_boss_manager=false 回退脚本机制。

-- 每频道每 Boss 的运行时状态：唯一键 (world_id, channel_id, def_key)。
create table if not exists wild_boss_state
(
    id             bigint auto_increment primary key comment '自增id',
    world_id       int          not null comment '大区id，对应 World.getId()',
    channel_id     int          not null comment '频道id，对应 Channel.getId()-1 的频道序号；每频道独立刷怪',
    def_key        varchar(64)  not null comment 'Boss定义key，对应 WildBossDefinitions 的 defKey，如 PIANUS_LEFT',
    status         varchar(16)  not null comment '状态：ALIVE=存活，DEAD=已死等待刷新，DISABLED=管理端禁用',
    mob_object_id  int          comment '当前存活怪物的objectId，死亡或禁用时为null',
    hp             bigint       comment '当前HP快照，管理端轮询展示用',
    max_hp         bigint       comment '最大HP快照',
    next_spawn_at  timestamp    comment '下次刷新时间戳；状态DEAD时由击杀回调按间隔计算',
    last_kill_at   timestamp    comment '最近一次击杀时间',
    last_killer_cid int         comment '最近一次击杀者角色id（伤害最高者）',
    last_killer_name varchar(64) comment '最近一次击杀者角色名',
    update_time    timestamp    comment '最后更新时间',
    unique key uk_wbs_scope (world_id, channel_id, def_key)
    ) comment = '野外Boss每频道运行时状态表';

-- 野外 Boss 击杀流水：一次击杀每个参与者一行（逐队员记录），party_id 把同队行关联起来。
create table if not exists wild_boss_kill
(
    id               bigint auto_increment primary key comment '自增id',
    world_id         int          not null comment '大区id',
    channel_id       int          not null comment '频道id',
    def_key          varchar(64)  not null comment 'Boss定义key',
    mob_id           int          not null comment '被击杀怪物mobId',
    killer_cid       int          comment '最后一击者角色id',
    killer_name      varchar(64)  comment '最后一击者角色名',
    party_id         bigint       comment '队伍id；solo为null，同一次击杀的队员行共享此值',
    participant_cid  int          not null comment '参与者角色id（每个造成伤害的玩家一行，含队员）',
    participant_name varchar(64)  comment '参与者角色名',
    participant_damage bigint     not null comment '参与者对本次击杀造成的真实伤害',
    is_mvp           tinyint      not null default 0 comment '是否伤害最高者：0否，1是',
    killed_at        timestamp    not null comment '击杀时间，每日记录按此字段筛选',
    respawn_at       timestamp    comment '该Boss本次击杀后的预计刷新时间',
    key idx_wbk_def_time (def_key, killed_at),
    key idx_wbk_player_time (participant_cid, killed_at),
    key idx_wbk_party (party_id)
    ) comment = '野外Boss击杀流水表（逐参与者/逐队员）';

-- 管理端对野外 Boss 的操作审计：立即刷/延迟/禁用/启用/改间隔等。
create table if not exists wild_boss_op_log
(
    id         bigint auto_increment primary key comment '自增id',
    operator   varchar(64)  not null comment '操作者账号（JWT 中的用户名）',
    op_type    varchar(32)  not null comment '操作类型：SPAWN_NOW/DELAY/ENABLE/DISABLE/SET_INTERVAL',
    world_id   int          comment '目标大区id，null表示全大区',
    channel_id int          comment '目标频道id，null表示全频道',
    def_key    varchar(64)  comment '目标Boss定义key，null表示全部',
    detail     varchar(512) comment '操作详情，如延迟秒数、新间隔等',
    op_at      timestamp    not null comment '操作时间',
    key idx_wbol_time (op_at)
    ) comment = '野外Boss管理操作审计表';

-- 迁移总开关：true=WildBossManager 接管（AreaBoss*.js 不再注册）；false=回退旧脚本机制。
-- 重启服务端生效；游戏定义本身在 Java 常量 WildBossDefinitions，不在此表热更。
insert into game_config (config_type, config_sub_type, config_clazz, config_code, config_value, config_desc)
select 'server', 'Game Mechanics', 'java.lang.Boolean', 'use_wild_boss_manager', 'true',
       '野外Boss管理总开关：true=服务端WildBossManager接管，false=回退AreaBoss脚本'
where not exists (select 1 from game_config where config_type = 'server' and config_code = 'use_wild_boss_manager');
