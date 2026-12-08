-- 组队副本按"完整链路"重构（2026-12-08）
-- 背景：V1.11.51 的 pq_config/pq_visit_log/pq_reward_config 按"地图条目"粒度是错误的孤立模型
--       （一个副本的多张阶段地图被拆成多个类型、全标无Boss/无限次）。本迁移建立正确的链路模型。
-- 旧表保留不删（数据兼容），新代码改用 pq_chain*；旧表在 V1.11.51 的孤立接口将下线。

-- 副本链路主表：一条 = 一个可管理的组队副本链路
CREATE TABLE IF NOT EXISTS pq_chain
(
    id             bigint auto_increment primary key comment '自增id',
    chain_key      varchar(32)  not null comment '链路标识=event脚本名(如 LudiPQ/PiratePQ/CWKPQ)',
    name_zh        varchar(64)  not null comment '副本中文名',
    entry_map_id   int          comment '入口地图id(脚本 entryMap)',
    exit_map_id    int          comment '出口地图id(脚本 exitMap)',
    time_limit_min int          comment '副本时限分钟(脚本 eventTime)，NULL=未配置',
    boss_mob_ids   varchar(256) comment '该链路中出现的boss mobId列表(逗号分隔，来自 getMonster)，空=无Boss(解谜型)',
    reward_npc     varchar(64)  comment '奖励发放NPC脚本名(getEventManager所在NPC)，NULL=未发现',
    daily_limit    int          not null default 0 comment '每日进入次数，0=不限(默认，行为不变)',
    enabled        tinyint      not null default 1 comment '是否启用该链路管理，1=启用 0=禁用',
    remark         varchar(256) comment '备注',
    unique key uk_chain_key (chain_key)
    ) comment = '组队副本链路主表(一条=一个完整副本链路)';

-- 链路阶段地图明细：一条 = 链路中的一张阶段地图（或连续地图段 min~max）
CREATE TABLE IF NOT EXISTS pq_chain_stage
(
    id          bigint auto_increment primary key comment '自增id',
    chain_key   varchar(32)  not null comment '所属链路标识(关联 pq_chain.chain_key)',
    stage_index int          not null default 0 comment '阶段序号(从0起)，0=非顺序/连续段',
    map_id      int          comment '单张阶段地图id(getInstanceMap/getMapInstance 提取)',
    map_id_min  int          comment '连续地图段起点(minMapId)，非连续段为NULL',
    map_id_max  int          comment '连续地图段终点(maxMapId)，非连续段为NULL',
    map_name    varchar(128) comment '地图中文名(来自 wz-zh-CN/String.wz/Map.img.xml)',
    remark      varchar(256) comment '备注(如该阶段的boss/玩法)',
    key idx_pqs_chain (chain_key)
    ) comment = '组队副本链路阶段地图明细表';

-- 链路奖励道具（只读展示，从奖励NPC的 gainItem 提取，不改玩法）
CREATE TABLE IF NOT EXISTS pq_chain_reward
(
    id         bigint auto_increment primary key comment '自增id',
    chain_key  varchar(32)  not null comment '所属链路标识',
    item_id    int          not null comment '奖励道具id(奖励NPC gainItem 第一个参数)',
    item_name  varchar(128) comment '道具名(只读展示，来自ItemInformationProvider)',
    source_npc varchar(64)  comment '来源NPC脚本名(证据)',
    key idx_pqr_chain (chain_key)
    ) comment = '组队副本链路奖励道具表(只读提取展示)';
