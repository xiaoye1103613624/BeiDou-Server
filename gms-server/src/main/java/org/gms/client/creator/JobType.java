/*
 * 192 登录皮肤模式创角职业映射表（BeiDou s9）。
 *
 * 设计口径（2026-11-27，用户拍板「30 职业全部真能创建」）：
 * - CREATE_CHAR 包在 192 模式发 job = 100000 + JobType.type（type code 即 192
 *   RaceSelect_new/order/192 的 30 个值，与外部 197 JobType.java 的 type 一致）。
 * - 083 模式仍发旧 job 0..4，走 CreateCharHandler 原 switch，零回归。
 * - type code 与角色内部 Job id 是两个不同空间（197 JobType 也分 type / jobId），
 *   本表把 type → s9 Job（已在 Job 枚举补齐）+ 出生规格，供 JobTypeCreator 建角。
 * - s9 Job.getById() 对未知 id 静默回落 BEGINNER，故新职业 job id 必须真实加入
 *   Job 枚举（见 Job.java 的 192 段），否则重登后职业丢失 —— 禁止静默降级。
 * - 出生规格以 197 JobType.java + CreateCharHandler.java:97-190 为权威；地图统一
 *   用 s9 确定存在的 MapId，避免引用 192 专属地图导致进图崩。
 */
package org.gms.client.creator;

import org.gms.client.Job;
import org.gms.constants.id.MapId;

/** 192 创角职业 type code → s9 内部 Job + 出生规格。 */
public enum JobType {
    // type, s9 内部 Job（Job 枚举 192 段）, 出生等级, 出生地图, 展示名
    RESISTANCE(0, Job.RESISTANCE_LEGIONNAIRE, 1, MapId.MUSHROOM_TOWN, "反抗者"),
    ADVENTURER(1, Job.BEGINNER, 1, MapId.MUSHROOM_TOWN, "冒险家"),
    KNIGHTS_OF_CYGNUS(2, Job.NOBLESSE, 1, MapId.STARTING_MAP_NOBLESSE, "骑士团"),
    ARAN(3, Job.LEGEND, 1, MapId.ARAN_TUTORIAL_START, "战神"),
    EVAN(4, Job.EVAN, 1, MapId.EVAN_TUTORIAL_START, "龙神"),
    WIND_ARCHER(5, Job.WIND_ARCHER_BEGINNER, 1, MapId.MUSHROOM_TOWN, "双弩精灵"),
    DEMON_SLAYER(6, Job.DEMON_SLAYER, 1, MapId.MUSHROOM_TOWN, "恶魔猎手"),
    PHANTOM(7, Job.PHANTOM, 1, MapId.MUSHROOM_TOWN, "幻影"),
    DUAL_BLADE(8, Job.BEGINNER, 1, MapId.DUALBLADE_TUTORIAL_START, "暗影双刀"),
    MIHILE(9, Job.MIHILE, 1, MapId.MUSHROOM_TOWN, "米哈尔"),
    LUMINOUS(10, Job.LUMINOUS, 1, MapId.MUSHROOM_TOWN, "夜光"),
    KAISER(11, Job.KAISER, 1, MapId.MUSHROOM_TOWN, "狂龙战士"),
    ANGELIC_BUSTER(12, Job.ANGELIC_BUSTER, 1, MapId.MUSHROOM_TOWN, "灵剑士"),
    CANNONEER(13, Job.BEGINNER, 1, MapId.MUSHROOM_TOWN, "火炮手"),
    XENON(14, Job.XENON, 1, MapId.MUSHROOM_TOWN, "尖兵"),
    ZERO(15, Job.ZERO, 100, MapId.MUSHROOM_TOWN, "神之子"),
    SHADE(16, Job.SHADE, 1, MapId.MUSHROOM_TOWN, "隐月"),
    PINK_BEAN(17, Job.PINK_BEAN, 10, MapId.MUSHROOM_TOWN, "品克缤"),
    KINESIS(18, Job.KINESIS, 10, MapId.MUSHROOM_TOWN, "超能力者"),
    CADENA(19, Job.CADENA, 10, MapId.MUSHROOM_TOWN, "魔链影士"),
    ILLIUM(20, Job.ILLIUM, 10, MapId.MUSHROOM_TOWN, "圣晶使徒"),
    ARK(21, Job.ARK, 1, MapId.MUSHROOM_TOWN, "影魂异人"),
    PATHFINDER(22, Job.BEGINNER, 1, MapId.MUSHROOM_TOWN, "古迹猎人"),
    HOYOUNG(23, Job.HOYOUNG, 1, MapId.MUSHROOM_TOWN, "虎影"),
    ADELE(24, Job.ADELE, 1, MapId.MUSHROOM_TOWN, "御剑骑士"),
    KAIN(25, Job.KAIN, 10, MapId.MUSHROOM_TOWN, "炼狱黑客"),
    YETI(26, Job.YETI, 10, MapId.MUSHROOM_TOWN, "白雪人"),
    LARA(27, Job.LARA, 1, MapId.MUSHROOM_TOWN, "元素师"),
    MOXUAN(1000, Job.MOXUAN, 1, MapId.MUSHROOM_TOWN, "墨玄"),
    HAYATO(1001, Job.HAYATO, 1, MapId.MUSHROOM_TOWN, "剑豪"),
    KANNA(1002, Job.KANNA, 1, MapId.MUSHROOM_TOWN, "阴阳师"),
    CHASE(1003, Job.CHASE, 1, MapId.MUSHROOM_TOWN, "林之灵");

    /** CREATE_CHAR 包在 192 模式发出的 job 字段偏移量。 */
    public static final int JOB_OFFSET = 100000;

    private final int type;
    private final Job job;
    private final int level;
    private final int map;
    private final String displayName;

    JobType(int type, Job job, int level, int map, String displayName) {
        this.type = type;
        this.job = job;
        this.level = level;
        this.map = map;
        this.displayName = displayName;
    }

    public int getType() { return type; }
    public Job getJob() { return job; }
    public int getLevel() { return level; }
    public int getMap() { return map; }
    public String getDisplayName() { return displayName; }

    public static JobType getByType(int type) {
        for (JobType t : values()) {
            if (t.type == type) {
                return t;
            }
        }
        return null;
    }

    /** 从 CREATE_CHAR 的 job 字段解析 192 type；非 192 偏移返回 null。 */
    public static JobType fromPacketJob(int job) {
        if (job < JOB_OFFSET) {
            return null;
        }
        return getByType(job - JOB_OFFSET);
    }
}
