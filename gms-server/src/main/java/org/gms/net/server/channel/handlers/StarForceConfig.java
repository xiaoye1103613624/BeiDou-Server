/*
 * StarForceConfig — 星之力（Star Force）强化配置中心（197 TMS280 原生数据移植）。
 *
 * 唯一数据来源（只读参考，未改动 197 目录）：
 *   1) E:/download/冒险岛TMS280/197/2026-05-16服务端带源码/server197/config/enhance.properties
 *      :7   START_DOWN=1        （配置覆盖值；代码默认 6）
 *      :10  CURSE_REDUCE_COUNT=1（配置覆盖值；代码默认 5）
 *      :13  BONUS_TIME=99       （配置覆盖值；代码默认 2）
 *      :16  START_CURSE=1       （配置覆盖值；代码默认 12）
 *      :23-58 六档星之碎片消耗表（enhance.meso.lv*.lv*）
 *      :89  enhance.success.rate=0*14 + 1*11（百分比整数，1-14 星 0%、15-25 星 1%）
 *      :94  enhance.add.success.rate=1（抓星星加成 1%）
 *   2) 同服务端 src/configs/EnhanceConfig.java:7-38 —— @Property 的 defaultValue：
 *      START_DOWN=6 / CURSE_REDUCE_COUNT=5 / BONUS_TIME=2 / START_CURSE=12，
 *      与 enhance.properties 实际值不同；本类以 197 服务端【代码默认值】为准，
 *      并保留 properties 实际覆盖值作注释，便于日后切换口径。
 *   3) 同服务端 src/constants/ItemConstants.java:3467-3513 EnhanceReward.init()：
 *      getRewardList(6) = enhance.success.rate（与 6 档消耗表同机制），
 *      Equip.getNeedStar() = getRewardList(6).get(enhance)（Equip.java:1934-1936）。
 *
 * 重要声明：以下数值【来自 197，非本端实测】。s9 无星之力原生规则表，
 * 本类是 197 数据的逐值转录，可单点修改；禁止散落到 handler 硬编码。
 */
package org.gms.net.server.channel.handlers;

/**
 * 星之力强化常量（197 原生值，非本端实测）。
 *
 * <p>下标约定：星级 n 的成功率/费用取数组下标 n（n=0..24 对应「从 n 星升到 n+1 星」），
 * 上限 25 星（s9 Equip.starForce 值域 0..25）。</p>
 */
public final class StarForceConfig {

    private StarForceConfig() {
        // 纯配置类，禁止实例化。
    }

    // -------------------------------------------------------------------------
    // 成功率表（197 enhance.properties:89 + ItemConstants.EnhanceReward.getRewardList(6)）
    // 1-14 星 0%，15-25 星 1%；单位=百分比整数，算法里 ×10 得千分比。
    // 即 defRate = SUCCESS_RATE[当前星] * 10（197 ItemScrollHandler.java:669）。
    // -------------------------------------------------------------------------
    /** 25 档基础成功率（%）：0..13=0，14..24=1（对应 1..25 星）。来自 197，非本端实测。 */
    public static final int[] SUCCESS_RATE = {
            0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0,
            1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1
    };

    /** 抓星星（幸运）道具附加成功率（%）：197 enhance.properties:94 = 1。 */
    public static final int ADD_SUCCESS_RATE = 1;

    /** 千分比随机上界：197 ItemScrollHandler.java:690 Randomizer.nextInt(1000)。 */
    public static final int RATE_SCALE = 1000;

    /** 星之力星级上限：s9 Equip.starForce 值域 0..25（Equip.java:85-91）。 */
    public static final int MAX_STAR = 25;

    // -------------------------------------------------------------------------
    // 失败分支阈值（197 EnhanceConfig.java:7-14 代码默认值；properties 覆盖值见注释）
    // -------------------------------------------------------------------------
    /** 开始可能降级的星级：197 默认 6（properties:7 实际配 1）；对应 Equip.getStartDown():1948-1951。 */
    public static final int START_DOWN = 6;
    /** 损坏时连续降星次数：197 默认 5（properties:10 实际配 1）；-1 表示降到当前星数（全掉）。 */
    public static final int CURSE_REDUCE_COUNT = 5;
    /** 连续失败几次后下必成：197 默认 2（properties:13 实际配 99）；-1 表示不用 BONUS。 */
    public static final int BONUS_TIME = 2;
    /** 开始可能损坏的星级：197 默认 12（properties:16 实际配 1）；对应 Equip.getStartCurse():1938-1946。 */
    public static final int START_CURSE = 12;

    // -------------------------------------------------------------------------
    // 星星道具 id（197 ItemScrollHandler.java:615-618 硬编码 4001839）。
    // -------------------------------------------------------------------------
    /** 星之碎片（每次强化消耗的星星道具 id）。来自 197，非本端实测。 */
    public static final int STAR_ITEM_ID = 4001839;

    // -------------------------------------------------------------------------
    // 费用表（星星消耗数量，即 197 的 getNeedStar() 数值来源之一）。
    // 197 enhance.properties:23-58 共 6 档，完整转录见下；如嫌长可只用 MESO_LV138_LVMAX，
    // 但本类保留全部 6 档以便后续按装备需求等级选档（197 ItemConstants.java:451-479）。
    // 注意：费用表与成功率表同机制（EnhanceReward.getRewardList(type)），
    // 本端只用到成功率表（rank=6），费用表用于展示/后续接线，不参与 toStarForce 算法。
    // -------------------------------------------------------------------------
    /** 0-94 级装备，1-5 星费用（197 enhance.properties:23）。 */
    public static final int[] MESO_LV0_LV94 = {28, 28, 29, 30, 37};
    /** 95-107 级装备，1-8 星费用（197 :30）。 */
    public static final int[] MESO_LV95_LV107 = {36, 36, 37, 38, 51, 58, 60, 67};
    /** 108-117 级装备，1-10 星费用（197 :37）。 */
    public static final int[] MESO_LV108_LV117 = {48, 48, 52, 59, 68, 77, 89, 98, 112, 126};
    /** 118-127 级装备，1-15 星费用（197 :44）。 */
    public static final int[] MESO_LV118_LV127 = {57, 57, 59, 68, 77, 89, 98, 112, 126, 139, 150, 168, 182, 201, 220};
    /** 128-137 级装备，1-20 星费用（197 :51）。 */
    public static final int[] MESO_LV128_LV137 = {60, 60, 63, 69, 78, 90, 101, 113, 127, 141, 159, 172, 189, 202, 221, 246, 269, 298, 312, 333};
    /** 138 级以上装备，1-25 星费用（197 :58）。 */
    public static final int[] MESO_LV138_LVMAX = {
            100, 138, 168, 198, 238, 268, 289, 331, 359, 384, 458, 498, 536,
            659, 781, 802, 926, 2449, 2484, 2503, 2638, 2767, 2899, 2922, 5059
    };

    /** 极品（superior）装备费用倍率：197 enhance.properties:65 enhance.meso.special=3。 */
    public static final int MESO_SPECIAL_MULTIPLIER = 3;

    /**
     * 按当前星数取基础成功率（千分比）。
     *
     * @param stars 当前星数 0..25；越界夹取，25 星（已满）返回 0（不可继续升）。
     * @return defRate = getNeedStar()*10（197 ItemScrollHandler.java:669）。
     */
    public static int baseRatePerMil(int stars) {
        int idx = Math.max(0, Math.min(stars, SUCCESS_RATE.length - 1));
        return SUCCESS_RATE[idx] * 10;
    }

    /**
     * 按星级选费用档（197 ItemConstants.java:451-479 的 type 判定，按需求等级 reqLevel）。
     *
     * <p>仅费用展示/后续接线用，toStarForce 算法本身不读本方法。</p>
     *
     * @param reqLevel 装备需求等级
     * @param stars    当前星数（0-based 下标）
     * @return 升下一星需要的星之碎片数量；超档/越界返回 0
     */
    public static int starCost(int reqLevel, int stars) {
        int[] table;
        if (reqLevel <= 94) {
            table = MESO_LV0_LV94;
        } else if (reqLevel <= 107) {
            table = MESO_LV95_LV107;
        } else if (reqLevel <= 117) {
            table = MESO_LV108_LV117;
        } else if (reqLevel <= 127) {
            table = MESO_LV118_LV127;
        } else if (reqLevel <= 137) {
            table = MESO_LV128_LV137;
        } else {
            table = MESO_LV138_LVMAX;
        }
        return (stars >= 0 && stars < table.length) ? table[stars] : 0;
    }
}
