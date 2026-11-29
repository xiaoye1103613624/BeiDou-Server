/*
 * DailyGiftRewards — 192 原生 28 天每日礼物奖励表（slot2 独立，不触碰 DailyCheckin*）。
 *
 * 等级门 MIN_LEVEL=33 与 192 原生 DAILYGIFTDATA.nLevelMin 对齐（协议证据 §4.1；
 * 题述固定 33）。杀怪门 KILL_QUEST_ID=4512 来自本端真实 quest 配置：
 * - gms-server/wz/Quest.wz/Check.img.xml:50708-50727：quest 4512 "The great secret reveals"
 *   的 completeReq 为单条 MobRequirement（mob 9420512，count=300），无职业限制，
 *   lvmin=30、前置 quest 4511 完成；与 192「等级范围怪物 300 只」门语义等价。
 * - 权威状态以 Character.getQuestStatus(4512) == 2（COMPLETED）为准（协议证据 §3.1），
 *   quest 进度由本端 Character.raiseQuestMobCount 在杀怪时累计，非本地假计数。
 * - 若运维改用了其它自建 300 杀怪 quest，只需改本常量并同步文档说明，handler 无需改动。
 *
 * 奖励表：28 天，道具均为 v83 客户端真实存在的物品（红/蓝药水、卷轴、喇叭、gachapon 券等），
 * 与 DailyCheckinRewards 同款校验来源；每天 itemId + count + mesos，由 grantDay 统一发放。
 */
package org.gms.server;

import org.gms.client.Client;
import org.gms.client.Character;
import org.gms.client.QuestStatus;
import org.gms.client.inventory.manipulator.InventoryManipulator;

import java.time.LocalDate;

public final class DailyGiftRewards {
    public static final int CYCLE_DAYS = 28;
    public static final int MIN_LEVEL = 33;      // 192 DAILYGIFTDATA.nLevelMin（题述固定 33）
    public static final int KILL_QUEST_ID = 4512; // 本端真实 MobRequirement(300) quest，见文件头说明
    public static final int KILL_MOB_ID = 9420512; // quest 4512 Check.img.xml:50722 的 MobRequirement.id
    public static final int KILL_REQUIRED = 300;  // quest 4512 的 count=300，快照/文档展示用

    public record Reward(int itemId, int count, int mesos) {}

    /**
     * 0x3722 快照包尾的活动日期区间（月/日，4 字节 writeByte）。
     * 与 DailyGiftStore 的 monthKey(YYYYMM) 语义一致：奖励窗口按自然月滚动，
     * start=当月1日，end=当月最后一日；由服务端在发包时按当前日期计算，
     * 不再让客户端写死假数据。年份不进协议（月+日 4 字节足够展示区间）。
     */
    public record Period(int startMonth, int startDay, int endMonth, int endDay) {}

    /** 当前自然月日期区间（Asia/Shanghai 由部署环境保证）。 */
    public static Period currentPeriod() {
        LocalDate now = LocalDate.now();
        return new Period(now.getMonthValue(), 1,
                now.getMonthValue(), now.lengthOfMonth());
    }

    private static final Reward[] DAYS;
    static {
        // 28 天真实表：前段药水成长，中段卷轴/喇叭，里程碑日（7/14/21/28）加大额 mesos。
        // 每项 Reward(itemId, count, mesos)：itemId 为 v83 真道具，count 为数量，mesos 为额外金币。
        DAYS = new Reward[] {
            new Reward(2000000, 5,  1_000),    // D1  红药水x5
            new Reward(2000001, 5,  2_000),    // D2  蓝药水x5
            new Reward(2000002, 3,  3_000),    // D3  橙药水x3
            new Reward(2000012, 3,  5_000),    // D4  万能药水x3
            new Reward(2000005, 10, 8_000),    // D5  力量药水x10
            new Reward(2000006, 10, 10_000),   // D6  敏捷药水x10
            new Reward(5220000, 1,  20_000),   // D7  Gachapon券x1（里程碑）
            new Reward(2000007, 10, 15_000),   // D8  智力药水x10
            new Reward(2000008, 10, 15_000),   // D9  运气药水x10
            new Reward(2040001, 3,  30_000),   // D10 好运卷x3
            new Reward(2040002, 3,  30_000),   // D11 装备保护卷x3
            new Reward(2041001, 2,  50_000),   // D12 武器攻击卷x2
            new Reward(2041002, 2,  50_000),   // D13 武器幸运卷x2
            new Reward(2340000, 10, 100_000),  // D14 白色卷轴x10（里程碑）
            new Reward(2340001, 5,  80_000),   // D15 黑色卷轴x5
            new Reward(2049100, 1,  120_000),  // D16 混沌卷轴x1
            new Reward(2049101, 1,  120_000),  // D17 高级混沌卷x1
            new Reward(5180000, 5,  150_000),  // D18 金喇叭x5
            new Reward(5180001, 5,  150_000),  // D19 银喇叭x5
            new Reward(2000005, 100, 1_000_000),// D20 力量药水x100 + 100万
            new Reward(2049102, 1,  200_000),  // D21 超级混沌卷x1（里程碑）
            new Reward(2049300, 1,  200_000),  // D22 潜力卷x1
            new Reward(2040013, 3,  200_000),  // D23 守护卷x3
            new Reward(2040014, 3,  200_000),  // D24 热情卷x3
            new Reward(2040015, 3,  250_000),  // D25 智慧的卷x3
            new Reward(2340000, 20, 500_000),  // D26 白色卷轴x20
            new Reward(5220000, 3,  500_000),  // D27 Gachapon券x3
            new Reward(2000000, 99, 2_000_000),// D28 红药水x99 + 200万（里程碑）
        };
    }

    private DailyGiftRewards() {}

    /**
     * 直读 Java 常量表（不经过缓存），仅供 DailyGiftConfigManager.reload() 作回退/打底。
     * 不得反向调用 Manager，避免加载时递归。
     */
    public static Reward defaultReward(int day) {
        return (day >= 1 && day <= DAYS.length) ? DAYS[day - 1] : null;
    }

    /** 当前生效配置（DB 权威，表空回退常量）。 */
    private static Reward current(int day) {
        return org.gms.server.daily.DailyGiftConfigManager.reward(day);
    }

    /** 第 day 天的展示/发奖道具 ID（1..28；越界返回 0）。 */
    public static int itemId(int day) {
        Reward r = current(day);
        return r != null ? r.itemId() : 0;
    }

    /** 第 day 天的道具数量（1..28；越界返回 0）。 */
    public static int count(int day) {
        Reward r = current(day);
        return r != null ? r.count() : 0;
    }

    /** 第 day 天额外附赠的 mesos（1..28；越界返回 0）。 */
    public static int mesos(int day) {
        Reward r = current(day);
        return r != null ? r.mesos() : 0;
    }

    /**
     * 杀怪门是否达标：quest 4512 完成（getQuestStatus==2）即视为今日狩猎达标。
     * 权威计数由本端 quest 系统维护（Character.raiseQuestMobCount），客户端只读展示。
     */
    public static boolean questDone(Character player) {
        return player.getQuestStatus(KILL_QUEST_ID) == 2;
    }

    /**
     * 快照里的 killCount：quest 4512 的真实进度（9420512 的击杀数，封顶 300）。
     * quest 未开始/无进度时返回 0；这是服务端的真 quest 数据，不是本地假计数。
     */
    public static int killCount(Character player) {
        if (!questDone(player)) {
            QuestStatus qs = player.getQuest(KILL_QUEST_ID);
            if (qs == null) return 0;
            String raw = qs.getProgress(KILL_MOB_ID);
            try {
                return Math.min(KILL_REQUIRED, Integer.parseInt(raw));
            } catch (NumberFormatException e) {
                return 0;
            }
        }
        return KILL_REQUIRED; // 已完成 quest 视为 300/300，快照展示封顶
    }

    /**
     * 服务端权威发放第 day 天奖励：mesos + 道具尽力发放。
     * 仅当 day 在 1..28 内返回 true；调用方（DailyGiftHandler）负责所有前置门控。
     */
    public static boolean grantDay(Client c, int day) {
        Reward r = current(day);
        if (r == null) return false;
        if (r.mesos() > 0) c.getPlayer().gainMeso(r.mesos(), true);
        InventoryManipulator.addById(c, r.itemId(), (short) r.count(), -1L);
        return true;
    }
}
