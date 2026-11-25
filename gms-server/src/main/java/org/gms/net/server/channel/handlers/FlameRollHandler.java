/*
 * 火花（NirvanaFlame）roll 算法 —— 197 TMS280 火花移植，s9 服务端数据层。
 * 仅纯算法：不接协议、不接 DB、不接客户端（任务边界）。
 */
package org.gms.net.server.channel.handlers;

import org.gms.client.inventory.Equip;
import org.gms.client.inventory.NirvanaFlame;
import org.gms.util.Randomizer;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 按 197 config/nflame.properties 概率表生成火花属性，写入 {@link Equip#setNirvanaFlame}。
 *
 * <p><b>概率表来源与诚实边界：</b>
 * <ul>
 *   <li>来自 197 原始证据的值：条数走 entry.chance（1~4 条）；等级权重
 *       entry.level.rate 的 1=100、2=30、9=1；词条权重 flag.str.chance=70；
 *       level.range.data 定义品质/等级区间 1~9。</li>
 *   <li>197 原文以「...」省略的中间档（等级 3~8 权重、其余 flag.chance、
 *       各 flag 每级数值）本机无源码可读，下表为<b>重建值</b>（已逐项标注），
 *       全部集中在本类常量，拿到 197 原表后可单点替换，不影响算法。</li>
 * </ul>
 *
 * <p>qualityCap 语义：品质/等级上限，用于夹取每条词条的等级到 [1, min(9, qualityCap)]；
 * 传入 <=0 时按 9 处理。这是纯算法约定，非协议字段。
 */
public final class FlameRollHandler {

    private static final int MAX_LEVEL = 9;

    /** 词条（flag）顺序：19 个，逐字对应 197 NirvanaFlame 字段。 */
    private static final List<String> FLAG_ORDER = List.of(
            "nstr", "ndex", "nint", "nluk", "nhp", "nmp", "nwatk", "nmatk",
            "nwdef", "nmdef", "nacc", "navoid", "nhands", "nspeed", "njump",
            "nbossDamage", "nignorePDR", "ntotalDamage", "nallStat"
    );

    /** 条数权重（entry.chance，1~4 条）。来自 197 的 1~4 条范围；具体权重为重建值。 */
    private static final Map<Integer, Integer> ENTRY_COUNT_WEIGHTS = Map.of(
            1, 50,
            2, 30,
            3, 15,
            4, 5
    );

    /**
     * 等级权重（entry.level.rate）：完整取自 197 config/nflame.properties，
     * 1=100;2=30;3=30;4=20;5=10;6=5;7=3;8=2;9=1（不是重建值，2026-11-25 校正）。
     */
    private static final Map<Integer, Integer> ENTRY_LEVEL_WEIGHTS = Map.of(
            1, 100,
            2, 30,
            3, 30,
            4, 20,
            5, 10,
            6, 5,
            7, 3,
            8, 2,
            9, 1
    );

    /**
     * 词条权重（flag.*.chance）：完整取自 197 config/nflame.properties（2026-11-25 校正）。
     * 19 个 flag 与 197 逐项一致：主属性/双属性 70，hp/mp/spd/jmp 100，
     * wtk/mtk/allstat 50，def 70，boss/dmg 30。名字映射到 NirvanaFlame 字段。
     */
    private static final Map<String, Integer> FLAG_WEIGHTS = Map.ofEntries(
            Map.entry("nstr", 70),
            Map.entry("ndex", 70),
            Map.entry("nint", 70),
            Map.entry("nluk", 70),
            Map.entry("nhp", 100),
            Map.entry("nmp", 100),
            Map.entry("nwatk", 50),
            Map.entry("nmatk", 50),
            Map.entry("nwdef", 70),
            Map.entry("nmdef", 70),
            Map.entry("nacc", 70),
            Map.entry("navoid", 70),
            Map.entry("nhands", 50),
            Map.entry("nspeed", 100),
            Map.entry("njump", 100),
            Map.entry("nbossDamage", 30),
            Map.entry("nignorePDR", 30),
            Map.entry("ntotalDamage", 30),
            Map.entry("nallStat", 50)
    );

    /**
     * 每级数值（重建值）：等级 N → 数值 = N × 本系数。
     * 百分比类（boss/无视/总伤害/全属性）系数 1，即 1~9 级对应 1%~9%；
     * hp/mp 系数 5，其余固定值属性系数 1。197 原生数值表缺失，勿当作官方值。
     */
    private static final int VALUE_PER_LEVEL = 1;
    private static final int HP_MP_VALUE_PER_LEVEL = 5;

    private FlameRollHandler() {
    }

    /**
     * 纯算法：roll 一条火花（1~4 个词条，每词条 1~9 级），写入装备并返回结果容器。
     *
     * @param equip      目标装备；null 时返回 null（不写任何状态）
     * @param qualityCap 品质/等级上限，夹取到 [1,9]；<=0 视为 9
     */
    public static NirvanaFlame roll(Equip equip, int qualityCap) {
        if (equip == null) {
            return null;
        }
        int cap = qualityCap <= 0 ? MAX_LEVEL : Math.min(qualityCap, MAX_LEVEL);

        int entryCount = weightedInt(ENTRY_COUNT_WEIGHTS);
        Map<String, Integer> rolled = new LinkedHashMap<>();
        int representativeIndex = 0;   // 0 = 无命中；1..19 对应 FLAG_ORDER 下标+1
        int representativeValue = -1;  // 命中数值最高者作为 spark 代表 id（并列取 FLAG_ORDER 靠前者）
        for (int i = 0; i < entryCount; i++) {
            String flag = weightedString(FLAG_WEIGHTS, FLAG_ORDER);
            int level = Math.min(cap, weightedInt(ENTRY_LEVEL_WEIGHTS));
            int perLevel = ("nhp".equals(flag) || "nmp".equals(flag))
                    ? HP_MP_VALUE_PER_LEVEL : VALUE_PER_LEVEL;
            int value = level * perLevel;
            // 同一 flag 多次命中时累加（197 add 语义）。
            int newValue = rolled.merge(flag, value, Integer::sum);
            if (newValue > representativeValue) {
                representativeValue = newValue;
                representativeIndex = FLAG_ORDER.indexOf(flag) + 1;
            }
        }

        NirvanaFlame flame = NirvanaFlame.fromRoll(rolled);
        equip.setNirvanaFlame(flame);
        // 2026-11-25 缺口2：旧协议只下发 spark 单列（short），19 维另存 V1.11.35 新列。
        // 重登后 19 维从新列恢复；spark 写「命中数值最高的 flag 索引(1..19)」，
        // 让只认 spark 的旧 tooltip / 发包至少不丢一个代表词条（非完整显示，真实词条需新协议）。
        equip.setSpark((short) representativeIndex);
        return flame;
    }

    /** 按 Map&lt;Integer,Integer&gt; 权重取一个 key（整数键权重表）。 */
    private static int weightedInt(Map<Integer, Integer> weights) {
        int total = 0;
        for (int w : weights.values()) {
            total += w;
        }
        int pick = Randomizer.nextInt(total);
        for (Map.Entry<Integer, Integer> e : weights.entrySet()) {
            pick -= e.getValue();
            if (pick < 0) {
                return e.getKey();
            }
        }
        // 浮点误差/脏表兜底：返回权重最大的键或任意键均可，取首个
        return weights.keySet().iterator().next();
    }

    /** 按 Map&lt;String,Integer&gt; 权重取一个词条；order 固定遍历顺序保证结果可复现。 */
    private static String weightedString(Map<String, Integer> weights, List<String> order) {
        int total = 0;
        for (String flag : order) {
            total += weights.getOrDefault(flag, 0);
        }
        int pick = Randomizer.nextInt(total);
        for (String flag : order) {
            pick -= weights.getOrDefault(flag, 0);
            if (pick < 0) {
                return flag;
            }
        }
        return order.get(0);
    }
}
