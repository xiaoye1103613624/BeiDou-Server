package org.gms.server.daily;

import com.alibaba.fastjson2.JSON;
import com.alibaba.fastjson2.JSONArray;
import com.alibaba.fastjson2.JSONObject;
import lombok.extern.slf4j.Slf4j;
import org.gms.dao.entity.DailyCheckinRewardDO;
import org.gms.dao.mapper.DailyCheckinRewardMapper;
import org.gms.manager.ServerManager;
import org.gms.server.DailyCheckinRewards;

import java.util.ArrayList;
import java.util.List;

/**
 * 每日签到奖励配置缓存（DB 权威，Web 可配，reload 热更）。
 * 照 WitchConfigManager 的 volatile 不可变快照 + synchronized reload 骨架。
 *
 * 兼容语义（与魔女森林「严格 DB」不同）：DB 表空或读取异常时回退到
 * {@link DailyCheckinRewards#defaultReward(int)} 的 Java 常量表，保证未执行迁移脚本也能开服。
 * 回退取值走 defaultReward() 直读常量数组，不经过本缓存，避免递归。
 */
@Slf4j
public final class DailyCheckinConfigManager {
    /** 28 天快照（下标 0..27 对应 day 1..28），整体不可变、原子替换。 */
    private static volatile DailyCheckinRewards.Reward[] days = new DailyCheckinRewards.Reward[0];
    private static volatile boolean loaded = false;
    /** true=当前快照含 DB 数据；false=整表来自 Java 常量回退（供 reload 状态反馈）。 */
    private static volatile boolean dbBacked = false;

    private DailyCheckinConfigManager() { }

    private static DailyCheckinRewardMapper mapper() {
        return ServerManager.getApplicationContext().getBean(DailyCheckinRewardMapper.class);
    }

    /**
     * 启动/热更：全量读表 → 以常量表打底 → 按 day 覆盖 DB 行 → 28 天快照原子替换。
     * 缺天补常量（不破坏开服）；DB 无有效行时整表回退常量并置 dbBacked=false。
     */
    public static synchronized void reload() {
        DailyCheckinRewards.Reward[] snapshot = defaults();
        boolean fromDb = false;
        try {
            List<DailyCheckinRewardDO> rows = new ArrayList<>(mapper().selectAll());
            if (rows.isEmpty()) {
                log.info("[DailyCheckinConfig] DB empty, fallback to Java constant table (days={})", snapshot.length);
            } else {
                int applied = 0;
                for (DailyCheckinRewardDO row : rows) {
                    Integer day = row.getDay();
                    if (day == null || day < 1 || day > DailyCheckinRewards.CYCLE_DAYS) continue;
                    snapshot[day - 1] = new DailyCheckinRewards.Reward(
                            row.getIconItemId() == null ? 0 : row.getIconItemId(),
                            toInt(row.getMesos()),
                            parseGrants(row.getGrantsJson()));
                    applied++;
                }
                fromDb = applied > 0;
                if (!fromDb) log.warn("[DailyCheckinConfig] no valid day rows, fallback to Java constant table");
            }
        } catch (Exception e) {
            log.error("[DailyCheckinConfig] reload failed, fallback to Java constant table", e);
            snapshot = defaults();
        }
        days = snapshot;
        dbBacked = fromDb;
        loaded = true;
        log.info("[DailyCheckinConfig] reloaded: days={} source={}",
                days.length, dbBacked ? "DB" : "Java-constant-fallback");
    }

    /** 从 Java 常量表构造 28 天快照（直读常量，不经过缓存）。 */
    private static DailyCheckinRewards.Reward[] defaults() {
        DailyCheckinRewards.Reward[] arr = new DailyCheckinRewards.Reward[DailyCheckinRewards.CYCLE_DAYS];
        for (int d = 1; d <= DailyCheckinRewards.CYCLE_DAYS; d++) {
            arr[d - 1] = DailyCheckinRewards.defaultReward(d);
        }
        return arr;
    }

    private static int toInt(Long v) { return v == null ? 0 : v.intValue(); }

    /** grants_json → Grant[]；容错：null / 非法 JSON 返回空数组（只发 mesos）。 */
    private static DailyCheckinRewards.Grant[] parseGrants(String json) {
        if (json == null || json.isBlank()) return new DailyCheckinRewards.Grant[0];
        try {
            JSONArray arr = JSON.parseArray(json);
            if (arr == null || arr.isEmpty()) return new DailyCheckinRewards.Grant[0];
            List<DailyCheckinRewards.Grant> out = new ArrayList<>(arr.size());
            for (int i = 0; i < arr.size(); i++) {
                JSONObject o = arr.getJSONObject(i);
                if (o == null) continue;
                Integer itemId = o.getInteger("itemId");
                Integer qty = o.getInteger("qty");
                if (itemId == null || itemId <= 0) continue;
                out.add(new DailyCheckinRewards.Grant(itemId, qty == null ? 1 : qty));
            }
            return out.toArray(new DailyCheckinRewards.Grant[0]);
        } catch (Exception e) {
            log.warn("[DailyCheckinConfig] bad grants_json, treating as empty: {}", json, e);
            return new DailyCheckinRewards.Grant[0];
        }
    }

    /** 供 DailyCheckinRewards 读取第 day 天配置（未加载时自动触发一次加载）。 */
    public static DailyCheckinRewards.Reward reward(int day) {
        ensureLoaded();
        DailyCheckinRewards.Reward[] cur = days;
        return (day >= 1 && day <= cur.length) ? cur[day - 1] : null;
    }

    public static void ensureLoaded() {
        if (!loaded) reload();
    }

    // ---------- 状态反馈 ----------
    public static int dayCount() { return days.length; }
    public static boolean isDbBacked() { return dbBacked; }
    public static boolean isLoaded() { return loaded; }
}
