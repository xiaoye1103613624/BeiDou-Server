package org.gms.server.daily;

import lombok.extern.slf4j.Slf4j;
import org.gms.dao.entity.DailyGiftRewardDO;
import org.gms.dao.mapper.DailyGiftRewardMapper;
import org.gms.manager.ServerManager;
import org.gms.server.DailyGiftRewards;

import java.util.ArrayList;
import java.util.List;

/**
 * 每日礼物奖励配置缓存（DB 权威，Web 可配，reload 热更）。
 * 与 DailyCheckinConfigManager 同构；兼容语义：DB 表空/异常时回退 Java 常量表。
 */
@Slf4j
public final class DailyGiftConfigManager {
    /** 28 天快照（下标 0..27 对应 day 1..28），整体不可变、原子替换。 */
    private static volatile DailyGiftRewards.Reward[] days = new DailyGiftRewards.Reward[0];
    private static volatile boolean loaded = false;
    private static volatile boolean dbBacked = false;

    private DailyGiftConfigManager() { }

    private static DailyGiftRewardMapper mapper() {
        return ServerManager.getApplicationContext().getBean(DailyGiftRewardMapper.class);
    }

    /**
     * 启动/热更：全量读表 → 以常量表打底 → 按 day 覆盖 DB 行 → 28 天快照原子替换。
     * 缺天补常量；DB 无有效行时整表回退常量并置 dbBacked=false。
     */
    public static synchronized void reload() {
        DailyGiftRewards.Reward[] snapshot = defaults();
        boolean fromDb = false;
        try {
            List<DailyGiftRewardDO> rows = new ArrayList<>(mapper().selectAll());
            if (rows.isEmpty()) {
                log.info("[DailyGiftConfig] DB empty, fallback to Java constant table (days={})", snapshot.length);
            } else {
                int applied = 0;
                for (DailyGiftRewardDO row : rows) {
                    Integer day = row.getDay();
                    if (day == null || day < 1 || day > DailyGiftRewards.CYCLE_DAYS) continue;
                    snapshot[day - 1] = new DailyGiftRewards.Reward(
                            toInt(row.getItemId()),
                            toInt(row.getCount()),
                            toInt(row.getMesos()));
                    applied++;
                }
                fromDb = applied > 0;
                if (!fromDb) log.warn("[DailyGiftConfig] no valid day rows, fallback to Java constant table");
            }
        } catch (Exception e) {
            log.error("[DailyGiftConfig] reload failed, fallback to Java constant table", e);
            snapshot = defaults();
        }
        days = snapshot;
        dbBacked = fromDb;
        loaded = true;
        log.info("[DailyGiftConfig] reloaded: days={} source={}",
                days.length, dbBacked ? "DB" : "Java-constant-fallback");
    }

    private static DailyGiftRewards.Reward[] defaults() {
        DailyGiftRewards.Reward[] arr = new DailyGiftRewards.Reward[DailyGiftRewards.CYCLE_DAYS];
        for (int d = 1; d <= DailyGiftRewards.CYCLE_DAYS; d++) {
            arr[d - 1] = DailyGiftRewards.defaultReward(d);
        }
        return arr;
    }

    private static int toInt(Integer v) { return v == null ? 0 : v; }
    private static int toInt(Long v) { return v == null ? 0 : v.intValue(); }

    /** 供 DailyGiftRewards 读取第 day 天配置（未加载时自动触发一次加载）。 */
    public static DailyGiftRewards.Reward reward(int day) {
        ensureLoaded();
        DailyGiftRewards.Reward[] cur = days;
        return (day >= 1 && day <= cur.length) ? cur[day - 1] : null;
    }

    public static void ensureLoaded() {
        if (!loaded) reload();
    }

    public static int dayCount() { return days.length; }
    public static boolean isDbBacked() { return dbBacked; }
    public static boolean isLoaded() { return loaded; }
}
