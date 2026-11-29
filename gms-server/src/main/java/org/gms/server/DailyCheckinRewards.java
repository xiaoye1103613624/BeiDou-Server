/*
 * DailyCheckinRewards — 28天签到真实奖励表（2026-11-21 按需求包 README §7 示例配置）。
 * 每天可配：主 icon + mesos + 物品发放列表；tooltip 由本表自动生成（物品名查 ItemInformationProvider）。
 * 道具 ID 均为 GMS083 客户端真实存在的物品：红/蓝药水、白色卷轴、金喇叭、gachapon 券等。
 * THE ONE FILE TO EDIT to define real rewards.
 */
package org.gms.server;

import org.gms.client.Client;
import org.gms.client.inventory.manipulator.InventoryManipulator;
import org.gms.server.ItemInformationProvider;

public final class DailyCheckinRewards {
    public static final int CYCLE_DAYS = 28;
    public static final int MIN_LEVEL = 10;
    private static final int PLACEHOLDER_ICON = 2000000;   // basic potion, present in every v83 client

    public record Grant(int itemId, int qty) {}
    public record Reward(int iconItemId, int mesos, Grant[] grants) {}

    private static final Grant[] NONE = new Grant[0];
    private static final Reward[] DAYS;
    static {
        // 28天真实表：前7天新手成长，中期卷轴/喇叭，后期强化催化剂；第28天大额mesos。
        // 结构与需求包 README §7 一致：Reward(iconItemId, mesos, Grant[])。
        DAYS = new Reward[] {
            new Reward(2000000, 1_000,   new Grant[]{ new Grant(2000000, 5) }),    // D1  红药水x5
            new Reward(2000001, 2_000,   new Grant[]{ new Grant(2000001, 5) }),    // D2  蓝药水x5
            new Reward(2000002, 3_000,   new Grant[]{ new Grant(2000002, 3) }),    // D3  橙药水x3
            new Reward(2000012, 5_000,   new Grant[]{ new Grant(2000012, 3) }),    // D4  万能药水x3
            new Reward(2000005, 8_000,   new Grant[]{ new Grant(2000005, 10) }),   // D5  力量药水x10
            new Reward(2000006, 10_000,  new Grant[]{ new Grant(2000006, 10) }),   // D6  敏捷药水x10
            new Reward(5220000, 20_000,  new Grant[]{ new Grant(5220000, 1) }),    // D7  Gachapon券x1（README示例）
            new Reward(2000007, 15_000,  new Grant[]{ new Grant(2000007, 10) }),   // D8  智力药水x10
            new Reward(2000008, 15_000,  new Grant[]{ new Grant(2000008, 10) }),   // D9  运气药水x10
            new Reward(2040001, 30_000,  new Grant[]{ new Grant(2040001, 3) }),    // D10 好运卷x3
            new Reward(2040002, 30_000,  new Grant[]{ new Grant(2040002, 3) }),    // D11 装备保护卷x3
            new Reward(2041001, 50_000,  new Grant[]{ new Grant(2041001, 2) }),    // D12 武器攻击卷x2
            new Reward(2041002, 50_000,  new Grant[]{ new Grant(2041002, 2) }),    // D13 武器幸运卷x2
            new Reward(2340000, 100_000, new Grant[]{ new Grant(2340000, 10) }),   // D14 白色卷轴x10（README示例）
            new Reward(2340001, 80_000,  new Grant[]{ new Grant(2340001, 5) }),    // D15 黑色卷轴x5
            new Reward(2049100, 120_000, new Grant[]{ new Grant(2049100, 1) }),    // D16 混沌卷轴x1
            new Reward(2049101, 120_000, new Grant[]{ new Grant(2049101, 1) }),    // D17 高级混沌卷x1
            new Reward(5180000, 150_000, new Grant[]{ new Grant(5180000, 5) }),    // D18 金喇叭x5
            new Reward(5180001, 150_000, new Grant[]{ new Grant(5180001, 5) }),    // D19 银喇叭x5
            new Reward(2000005, 1_000_000, new Grant[]{ new Grant(2000005, 100) }),// D20 力量药水x100 + 100万（README示例）
            new Reward(2049102, 200_000, new Grant[]{ new Grant(2049102, 1) }),    // D21 超级混沌卷x1
            new Reward(2049300, 200_000, new Grant[]{ new Grant(2049300, 1) }),    // D22 潜力卷x1
            new Reward(2040013, 200_000, new Grant[]{ new Grant(2040013, 3) }),    // D23 守护卷x3
            new Reward(2040014, 200_000, new Grant[]{ new Grant(2040014, 3) }),    // D24 热情卷x3
            new Reward(2040015, 250_000, new Grant[]{ new Grant(2040015, 3) }),    // D25 智慧的卷x3
            new Reward(2340000, 500_000, new Grant[]{ new Grant(2340000, 20) }),   // D26 白色卷轴x20
            new Reward(5220000, 500_000, new Grant[]{ new Grant(5220000, 3) }),    // D27 Gachapon券x3
            new Reward(2000000, 2_000_000, new Grant[]{ new Grant(2000000, 99) }), // D28 红药水x99 + 200万
        };
    }

    private DailyCheckinRewards() {}

    /**
     * 直读 Java 常量表（不经过缓存），仅供 DailyCheckinConfigManager.reload() 作回退/打底。
     * 注意：本方法不得反向调用 Manager，否则加载时递归。
     */
    public static Reward defaultReward(int day) {
        return (day >= 1 && day <= DAYS.length) ? DAYS[day - 1] : null;
    }

    /** 当前生效配置（DB 权威，表空回退常量）。 */
    private static Reward current(int day) {
        return org.gms.server.daily.DailyCheckinConfigManager.reward(day);
    }

    public static int iconItemId(int day) {
        Reward r = current(day);
        return r != null ? r.iconItemId() : 0;
    }

    /**
     * 第 day 天展示给客户端的道具数量（0-based 无）。
     * 与 tooltip 中「xN」保持同一来源：取当天 grants[0].qty()（主 icon 对应道具）。
     * 多 grants 时只展示主道具数量；mesos 不计入数量，由 tooltip 单独展示。
     * D3 协议 0x3718 包尾 28×int rewardCounts 按 d=1..28 调用本方法写入。
     */
    public static int count(int day) {
        Reward r = current(day);
        if (r == null || r.grants() == null || r.grants().length == 0) return 0;
        return r.grants()[0].qty();
    }

    /** Grant the reward best-effort. Returns false only if the day is out of range. */
    public static boolean grantDay(Client c, int day) {
        Reward r = current(day);
        if (r == null) return false;
        if (r.mesos() > 0) c.getPlayer().gainMeso(r.mesos(), true);
        for (Grant g : r.grants())
            InventoryManipulator.addById(c, g.itemId(), (short) g.qty(), -1L);
        return true;
    }

    /** Multi-line hover tooltip for {@code day}. */
    public static String tooltip(int day) {
        Reward r = current(day);
        if (r == null) return "";
        StringBuilder sb = new StringBuilder("Day ").append(day).append('\n');
        for (Grant g : r.grants()) {
            String name = ItemInformationProvider.getInstance().getName(g.itemId());
            if (name == null || name.isBlank()) name = "Item " + g.itemId();
            sb.append("- ").append(name);
            if (g.qty() > 1) sb.append(" x").append(g.qty());
            sb.append('\n');
        }
        if (r.mesos() > 0)
            sb.append("- ").append(String.format("%,d", r.mesos())).append(" mesos\n");
        int len = sb.length();
        if (len > 0 && sb.charAt(len - 1) == '\n') sb.setLength(len - 1);
        return sb.toString();
    }
}
