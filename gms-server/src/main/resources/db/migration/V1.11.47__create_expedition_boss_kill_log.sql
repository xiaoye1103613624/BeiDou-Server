-- 远征 Boss 击杀审计（2026-12-07）
-- 背景：远征 boss 击杀原本只在 Expedition.bossLogs 内存列表写一行简短文本（Expedition.java:301-309），
--       关服即丢、无法筛选统计。本表把每次击杀的 开始/结束/耗时/队伍成员/个人伤害 落库，供审计。
-- 粒度：一次远征 Boss 击杀一行；队员个人伤害以 JSON 明细存 damage_detail，同时冗余关键统计列便于筛选。
-- 说明：仅新增表，不改 bosslog_daily/weekly（那是每日进入次数限制，语义不同）。

create table if not exists expedition_boss_kill_log
(
    id                 bigint auto_increment primary key comment '自增id',
    world_id           int          not null comment '大区id，来自 startMap.getWorld().getId()',
    channel_id         int          not null comment '频道id，1-based，来自 startMap.getChannelServer().getId()',
    expedition_type    varchar(32)  not null comment '远征类型枚举名，如 ZAKUM/HORNTAIL/SCARGA/PINKBEAN/CHAOS_ZAKUM，对应 ExpeditionType.name()',
    boss_mob_id        int          not null comment '被击杀的远征boss mobId（主体，如扎昆8800000/黑龙8810000）',
    boss_name          varchar(128) comment '被击杀boss名称（怪物名，I18nUtil解析后）',
    leader_cid         int          comment '远征队长角色id',
    leader_name        varchar(64)  comment '远征队长角色名',
    start_at           timestamp    not null comment '远征开始时间，来自 Expedition.startTime（Expedition.java:204 start()设置）',
    kill_at            timestamp    not null comment 'boss击杀时间，Expedition.monsterKilled回调时刻',
    duration_ms        bigint       not null comment '击杀耗时毫秒 = kill_at - start_at，直接存储便于统计（平均/最快/最慢）',
    participant_count  int          not null default 0 comment '造成过伤害的玩家数（takenDamage条目数）',
    party_member_count int          not null default 0 comment '远征在线成员数（getActiveMembers().size()）',
    killer_cid         int          comment '最后一击者角色id（Expedition.monsterKilled的chr参数）',
    killer_name        varchar(64)  comment '最后一击者角色名',
    mvp_cid            int          comment '伤害最高者角色id（Monster.getHighestDamagerId()）',
    mvp_name           varchar(64)  comment '伤害最高者角色名',
    mvp_damage         bigint       comment '伤害最高者的个人伤害',
    total_damage       bigint       comment '全员伤害合计（takenDamage求和）',
    damage_detail      text         comment '个人伤害明细JSON：[{cid,name,damage,isMvp,inParty}]，用于审计追溯/二次统计',
    key idx_ebk_type_time (expedition_type, kill_at),
    key idx_ebk_boss_time (boss_mob_id, kill_at),
    key idx_ebk_leader_time (leader_cid, kill_at),
    key idx_ebk_time (kill_at)
    ) comment = '远征Boss击杀审计表（开始/结束/耗时/队员/个人伤害）';
