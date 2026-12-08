/*
 * BeiDou-Server — 野外 Boss 服务端统一管理（WildBossManager）
 * Copyright (C) 2026 BeiDou-Server contributors
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU Affero General Public License as
 * published by the Free Software Foundation version 3.
 */
package org.gms.server.wildboss;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 野外 Boss 定义表（Java 常量，改后重启服务端生效）。
 *
 * <p>数据来自 v83 本地 WZ 与 AreaBoss*.js 脚本：
 * <ul>
 *   <li>21 个真实野外 boss 的 mobId / mapId：见 _xy_test_temp/areaboss_list.txt</li>
 *   <li>鱼王左右两条、蓝蘑菇王等 WZ 刷点：见 _xy_test_temp/full_report.txt</li>
 * </ul>
 *
 * <p>脚本原来统一是「启动即刷 + 每 3 小时检查补刷 + 随机坐标 + 公告」，
 * 因此这里默认 {@code baseIntervalSec = 10800}（3 小时）、{@code randomPosition = true}、
 * {@code announce = true}。鱼王按 WZ 原值：左 86400（24h）、右 129600（36h）；
 * 蓝蘑菇王按 WZ 82800（23h）。
 *
 * <p>迁移范围：21 个真实 boss。{@code AreaBossDoor1-6.js} 无 mobId/mapId，属场景机关，保留旧机制不管。
 */
public final class WildBossDefinitions {

    /** 坐标策略：固定点（用 spawnX/spawnY）或随机 X + 地面落点（沿用脚本 spawnMonsterOnGroundBelow）。 */
    public enum SpawnStrategy {
        FIXED,
        RANDOM
    }

    /** 定义项：一条 = 一个可由管理端单独控制的野外 Boss。 */
    public static final class Def {
        private final String defKey;
        private final int mobId;
        private final int mapId;
        private final String category;
        private final int baseIntervalSec;
        private final SpawnStrategy spawnStrategy;
        private final int spawnX;
        private final int spawnY;
        private final boolean randomPosition;
        private final boolean announce;
        private final String announceI18nKey;
        /** 随机坐标模式：Y 基准 + X 随机范围（X = randomXMin + random * randomXRange）。 */
        private final int spawnBaseY;
        private final int randomXMin;
        private final int randomXRange;
        /** 管理端改间隔的运行时覆盖值（秒，0=用基准值；重启还原为 Java 常量）。 */
        private volatile long intervalOverrideSec;

        public Def(String defKey, int mobId, int mapId, String category, int baseIntervalSec,
                   SpawnStrategy spawnStrategy, int spawnX, int spawnY, boolean randomPosition,
                   boolean announce, String announceI18nKey) {
            this(defKey, mobId, mapId, category, baseIntervalSec, spawnStrategy, spawnX, spawnY,
                    randomPosition, announce, announceI18nKey, spawnY, 0, 0);
        }

        public Def(String defKey, int mobId, int mapId, String category, int baseIntervalSec,
                   SpawnStrategy spawnStrategy, int spawnX, int spawnY, boolean randomPosition,
                   boolean announce, String announceI18nKey,
                   int spawnBaseY, int randomXMin, int randomXRange) {
            if (baseIntervalSec <= 0) {
                throw new IllegalArgumentException("baseIntervalSec must be positive: " + defKey);
            }
            this.defKey = defKey;
            this.mobId = mobId;
            this.mapId = mapId;
            this.category = category;
            this.baseIntervalSec = baseIntervalSec;
            this.spawnStrategy = spawnStrategy;
            this.spawnX = spawnX;
            this.spawnY = spawnY;
            this.randomPosition = randomPosition;
            this.announce = announce;
            this.announceI18nKey = announceKeyOr(announceI18nKey);
            this.spawnBaseY = spawnBaseY;
            this.randomXMin = randomXMin;
            this.randomXRange = randomXRange;
        }

        private static String announceKeyOr(String key) {
            return key == null ? DEFAULT_ANNOUNCE_KEY : key;
        }

        public String defKey() { return defKey; }
        public int mobId() { return mobId; }
        public int mapId() { return mapId; }
        public String category() { return category; }
        public int baseIntervalSec() { return baseIntervalSec; }
        public SpawnStrategy spawnStrategy() { return spawnStrategy; }
        public int spawnX() { return spawnX; }
        public int spawnY() { return spawnY; }
        public boolean randomPosition() { return randomPosition; }
        public boolean announce() { return announce; }
        public String announceI18nKey() { return announceI18nKey; }
        public int spawnBaseY() { return spawnBaseY; }
        public int randomXMin() { return randomXMin; }
        public int randomXRange() { return randomXRange; }
        public long getIntervalOverrideSec() { return intervalOverrideSec; }
        public void setIntervalOverrideSec(long v) { this.intervalOverrideSec = v; }
    }

    private static final int THREE_HOURS = 3 * 60 * 60;   // 10800 秒，脚本原值
    private static final String DEFAULT_ANNOUNCE_KEY = "WildBoss.default.announce";

    /** mobId/等级/最大HP（来自 wz/Mob.wz/<id>.img.xml 的 info，2026-12-07 提取）。 */
    private static final Map<String, int[]> MOB_META = new HashMap<>();
    static {
        MOB_META.put("MANO", new int[]{2220000, 20, 2000});
        MOB_META.put("STUMPY", new int[]{3220000, 35, 7000});
        MOB_META.put("FAUST_1", new int[]{5220002, 50, 9800});
        MOB_META.put("FAUST_2", new int[]{5220002, 50, 9800});
        MOB_META.put("KING_CLANG", new int[]{5220001, 55, 4000});
        MOB_META.put("MUSHMOM", new int[]{6130101, 60, 20000});
        MOB_META.put("ZOMBIE_MUSHMOM", new int[]{6300005, 65, 35000});
        MOB_META.put("JR_BALROG", new int[]{8130100, 80, 50000});
        MOB_META.put("TAE_ROON", new int[]{7220000, 71, 93000});
        MOB_META.put("KING_SAGE_CAT", new int[]{7220002, 77, 108000});
        MOB_META.put("GIANT_CENTIPEDE", new int[]{5220004, 50, 15000});
        MOB_META.put("BAMBOO_WARRIOR", new int[]{6090002, 68, 86890});
        MOB_META.put("DYLE", new int[]{6220000, 65, 31000});
        MOB_META.put("SNOW_WITCH", new int[]{6090001, 64, 7700});
        MOB_META.put("RICHE", new int[]{6090000, 74, 11000});
        MOB_META.put("SNOWMAN", new int[]{8220001, 90, 120000});
        MOB_META.put("SERUF", new int[]{4220001, 45, 2550});
        MOB_META.put("ELIZA", new int[]{8220000, 83, 87000});
        MOB_META.put("PIANUS_LEFT", new int[]{8510000, 110, 30000000});
        MOB_META.put("PIANUS_RIGHT", new int[]{8520000, 110, 24000000});
        MOB_META.put("TIMER_1", new int[]{5220003, 59, 21000});
        MOB_META.put("TIMER_2", new int[]{5220003, 59, 21000});
        MOB_META.put("TIMER_3", new int[]{5220003, 59, 21000});
        MOB_META.put("DODO", new int[]{8220004, 121, 5900000});
        MOB_META.put("LILYNUCH", new int[]{8220005, 131, 7600000});
        MOB_META.put("LYKA", new int[]{8220006, 141, 9300000});
        MOB_META.put("LEVIATHAN", new int[]{8220003, 120, 13400000});
        MOB_META.put("MANON", new int[]{8180000, 105, 3700000});
        MOB_META.put("GRIFFEY", new int[]{8180001, 105, 3700000});
        MOB_META.put("SCHOLAR_GHOST", new int[]{6090003, 62, 6000});
        MOB_META.put("NINE_TAILED_FOX", new int[]{7220001, 70, 89000});
        MOB_META.put("BOSS_MALE", new int[]{9400120, 95, 85000});
        MOB_META.put("DEO", new int[]{3220001, 38, 7700});
        MOB_META.put("SHADE", new int[]{5090000, 56, 30000});
        MOB_META.put("BLUE_MUSHMOM", new int[]{9400205, 90, 200000});
        MOB_META.put("MT09", new int[]{5120100, 54, 13500});
        MOB_META.put("ZENO", new int[]{6220001, 65, 36000});
        MOB_META.put("KIMERA", new int[]{8220002, 85, 96000});
        MOB_META.put("SNACK_BAR", new int[]{8220008, 85, 5000});
    }

    public static int levelOf(String defKey) {
        int[] m = MOB_META.get(defKey);
        return m == null ? 0 : m[1];
    }

    public static long maxHpOf(String defKey) {
        int[] m = MOB_META.get(defKey);
        return m == null ? 0 : m[2];
    }

    private static final Map<String, Def> DEFS = new LinkedHashMap<>();

    static {
        // ---- 金银岛及周边 ----
        addWz("MANO", 2220000, 104000400, "金银岛及周边", 2700, "WildBoss.mano.announce", 279, -496);
        add("STUMPY", 3220000, 101030404, "金银岛及周边", 2700, SpawnStrategy.RANDOM, 0, 0, true, true, "WildBoss.stumpy.announce", 1280, 400, 800);
        addWz("FAUST_1", 5220002, 100040105, "金银岛及周边", 2700, "WildBoss.faust.announce", 456, 278);
        addWz("FAUST_2", 5220002, 100040106, "金银岛及周边", 2700, "WildBoss.faust.announce", 474, 278);
        add("KING_CLANG", 5220001, 110040000, "金银岛及周边", 2700, SpawnStrategy.RANDOM, 0, 0, true, true, "WildBoss.kingClang.announce", 140, -1600, 2400);
        addWz("MUSHMOM", 6130101, 100000005, "金银岛及周边", 1800, "WildBoss.mushmom.announce", -649, 204);
        addWz("ZOMBIE_MUSHMOM", 6300005, 105070002, "金银岛及周边", 1800, "WildBoss.zombieMushmom.announce", 458, 395);
        addWz("JR_BALROG", 8130100, 105090900, "金银岛及周边", 14400, "WildBoss.jrBalrog.announce", 113, 83);

        // ---- 武陵 & 百草堂 ----
        add("TAE_ROON", 7220000, 250010304, "武陵&百草堂", 2700, SpawnStrategy.RANDOM, 0, 0, true, true, "WildBoss.taeRoon.announce", 390, -800, 700);
        add("KING_SAGE_CAT", 7220002, 250010504, "武陵&百草堂", 2700, SpawnStrategy.RANDOM, 0, 0, true, true, "WildBoss.kingSageCat.announce", 540, -500, 1300);
        addWz("GIANT_CENTIPEDE", 5220004, 251010102, "武陵&百草堂", 2700, "WildBoss.centipede.announce", 560, 50);
        addWz("BAMBOO_WARRIOR", 6090002, 800020120, "武陵&百草堂", 2700, "WildBoss.bamboo.announce", 560, 50);
        addWz("DYLE", 6220000, 107000300, "武陵&百草堂", 2700, "WildBoss.dyle.announce", 90, 119);

        // ---- 冰封雪域 ----
        addWz("SNOW_WITCH", 6090001, 211010000, "冰封雪域", 3600, "WildBoss.snowWitch.announce", 1375, -215);
        addWz("RICHE", 6090000, 211041100, "冰封雪域", 3600, "WildBoss.riche.announce", 1377, -32);
        addWz("SNOWMAN", 8220001, 211040101, "冰封雪域", 2700, "WildBoss.snowman.announce", 356, 262);

        // ---- 水下世界 & 天空之城 ----
        add("SERUF", 4220001, 230020100, "水下世界&天空之城", 2700, SpawnStrategy.RANDOM, 0, 0, true, true, "WildBoss.seruf.announce", 520, -1500, 2300);
        addWz("ELIZA", 8220000, 200010300, "水下世界&天空之城", 2700, "WildBoss.eliza.announce", 208, 83);
        // 鱼王：左右独立，按 WZ mobTime，固定坐标（左右两个点），共享全局倍率但基准不同
        addWz("PIANUS_LEFT", 8510000, 230040420, "水下世界&天空之城", 86400, "WildBoss.pianus.announce", 568, 133);
        addWz("PIANUS_RIGHT", 8520000, 230040420, "水下世界&天空之城", 129600, "WildBoss.pianus.announce", -459, 133);

        // ---- 玩具城 & 时间神殿 ----
        add("TIMER_1", 5220003, 220050100, "玩具城&时间神殿", 2700, SpawnStrategy.RANDOM, 0, 0, true, true, "WildBoss.timer.announce", 1030, -770, 770);
        add("TIMER_2", 5220003, 220050000, "玩具城&时间神殿", 2700, SpawnStrategy.RANDOM, 0, 0, true, true, "WildBoss.timer.announce", 1030, -1000, 1400);
        add("TIMER_3", 5220003, 220050200, "玩具城&时间神殿", 2700, SpawnStrategy.RANDOM, 0, 0, true, true, "WildBoss.timer.announce", 1030, -700, 1400);
        // 时间神殿三 boss：WZ mobTime=3600（1 小时），每频道独立
        addWz("DODO", 8220004, 270010500, "玩具城&时间神殿", 3600, "WildBoss.dodo.announce", 280, -938);
        addWz("LILYNUCH", 8220005, 270020500, "玩具城&时间神殿", 3600, "WildBoss.lilynouch.announce", 66, -921);
        addWz("LYKA", 8220006, 270030500, "玩具城&时间神殿", 3600, "WildBoss.lyka.announce", -20, -584);

        // ---- 神木村 & 米纳尔森林（脚本 8220003 @ 240040401）----
        add("LEVIATHAN", 8220003, 240040401, "神木村&米纳尔森林", 10800, SpawnStrategy.RANDOM, 0, 0, true, true, "WildBoss.leviathan.announce", 1125, -300, 600);
        // 喷火龙/格瑞芬多：WZ 240020401/240020101 mobTime=10800，脚本无对应，按 WZ 定时
        addWz("MANON", 8180000, 240020401, "神木村&米纳尔森林", 10800, "WildBoss.manon.announce", -7, 444);
        addWz("GRIFFEY", 8180001, 240020101, "神木村&米纳尔森林", 10800, "WildBoss.griffey.announce", 0, 432);

        // ---- 童话村 & 昭和村 ----
        addWz("SCHOLAR_GHOST", 6090003, 222010300, "童话村&昭和村", 3600, "WildBoss.scholarGhost.announce", 1846, 136);
        add("NINE_TAILED_FOX", 7220001, 222010310, "童话村&昭和村", 3600, SpawnStrategy.RANDOM, 0, 0, true, true, "WildBoss.nineTailedFox.announce", 33, -800, 1300);
        addWz("BOSS_MALE", 9400120, 801030000, "童话村&昭和村", 14400, "WildBoss.bossMale.announce", 1273, 306);

        // ---- 其他零散区域 ----
        addWz("DEO", 3220001, 260010201, "其他零散区域", 2700, "WildBoss.deo.announce", 645, 275);
        addWz("SHADE", 5090000, 103000105, "其他零散区域", 3600, "WildBoss.shade.announce", 1552, 181);
        // 蓝蘑菇王：日本隐藏图 800010100，WZ mobTime=82800（23h）
        addWz("BLUE_MUSHMOM", 9400205, 800010100, "其他零散区域", 82800, "WildBoss.blueMushmom.announce", 450, 73);
        // 外星章鱼闪电棒 MT-09：WZ 221030601 mobTime≈1140/1320/1980，取平均 20 分钟
        addWz("MT09", 5120100, 221030601, "其他零散区域", 1200, "WildBoss.mt09.announce", -2350, 763);
        addWz("ZENO", 6220001, 221040301, "其他零散区域", 10800, "WildBoss.zeno.announce", -4224, 776);
        add("KIMERA", 8220002, 261030000, "其他零散区域", 10800, SpawnStrategy.RANDOM, 0, 0, true, true, "WildBoss.kimera.announce", 180, -900, 900);
        // 脚本原生在 [[-626,-604],[735,-600]] 二选一，取其一（单点；多点随机后续扩展）
        addWz("SNACK_BAR", 8220008, 105090310, "其他零散区域", 10800, "WildBoss.snackBar.announce", -626, -604);
    }

    private static void add(String defKey, int mobId, int mapId, String category, String announceKey) {
        add(defKey, mobId, mapId, category, THREE_HOURS, announceKey);
    }

    private static void add(String defKey, int mobId, int mapId, String category, int intervalSec, String announceKey) {
        add(defKey, mobId, mapId, category, intervalSec, SpawnStrategy.RANDOM, 0, 0, true, true, announceKey);
    }

    /** 脚本迁移专用：固定 Y + X 随机范围（与 AreaBoss*.js 原生坐标一致，2026-12-07 修复 spos=null NPE）。 */
    private static void addScript(String defKey, int mobId, int mapId, String category, String announceKey,
                                  int baseY, int xMin, int xRange) {
        add(defKey, mobId, mapId, category, THREE_HOURS, SpawnStrategy.RANDOM, 0, 0, true, true,
                announceKey, baseY, xMin, xRange);
    }

    /** 脚本迁移专用：固定坐标点。 */
    private static void addScriptFixed(String defKey, int mobId, int mapId, String category, String announceKey,
                                       int x, int y) {
        add(defKey, mobId, mapId, category, THREE_HOURS, SpawnStrategy.FIXED, x, y, false, true, announceKey);
    }

    /** WZ 刷怪点 boss：固定坐标（来自 Map.wz 原始 x/y），2026-12-07 修复 (0,0) 无地形 NPE。 */
    private static void addWz(String defKey, int mobId, int mapId, String category, int intervalSec,
                              String announceKey, int x, int y) {
        add(defKey, mobId, mapId, category, intervalSec, SpawnStrategy.FIXED, x, y, false, true, announceKey);
    }

    private static void add(String defKey, int mobId, int mapId, String category, int intervalSec,
                            SpawnStrategy strategy, int spawnX, int spawnY, boolean randomPosition,
                            boolean announce, String announceKey) {
        add(defKey, mobId, mapId, category, intervalSec, strategy, spawnX, spawnY,
                randomPosition, announce, announceKey, spawnY, 0, 0);
    }

    private static void add(String defKey, int mobId, int mapId, String category, int intervalSec,
                            SpawnStrategy strategy, int spawnX, int spawnY, boolean randomPosition,
                            boolean announce, String announceKey, int spawnBaseY, int randomXMin, int randomXRange) {
        Def def = new Def(defKey, mobId, mapId, category, intervalSec, strategy,
                spawnX, spawnY, randomPosition, announce,
                announceKey == null ? DEFAULT_ANNOUNCE_KEY : announceKey,
                spawnBaseY, randomXMin, randomXRange);
        Def old = DEFS.putIfAbsent(defKey, def);
        if (old != null) {
            throw new IllegalStateException("Duplicate wild boss defKey: " + defKey);
        }
    }

    /** 全部定义（只读，按声明顺序）。 */
    public static List<Def> all() {
        return Collections.unmodifiableList(new ArrayList<>(DEFS.values()));
    }

    /** 按 defKey 取定义，不存在返回 null。 */
    public static Def get(String defKey) {
        return DEFS.get(defKey);
    }

    /** 定义总数，启动时日志用。 */
    public static int size() {
        return DEFS.size();
    }

    private static final java.util.Set<Integer> MANAGED_MOB_IDS = new java.util.HashSet<>();
    static {
        for (Def d : DEFS.values()) {
            MANAGED_MOB_IDS.add(d.mobId());
        }
    }

    /** 该 mobId 是否由 WildBossManager 接管（MapFactory 据此跳过 WZ mobTime 刷怪点，防双刷）。 */
    public static boolean isManagedMob(int mobId) {
        return MANAGED_MOB_IDS.contains(mobId);
    }

    private WildBossDefinitions() {
    }
}
