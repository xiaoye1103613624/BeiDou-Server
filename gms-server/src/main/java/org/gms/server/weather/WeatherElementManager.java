package org.gms.server.weather;

import com.mybatisflex.core.query.QueryWrapper;
import lombok.extern.slf4j.Slf4j;
import org.gms.dao.entity.WeatherElementRuleDO;
import org.gms.dao.mapper.WeatherElementRuleMapper;
import org.gms.manager.ServerManager;
import org.gms.server.life.Element;

import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 天气×元素倍率快照（2026-11-23）。照 WeatherConfigManager 的
 * volatile 不可变快照 + synchronized reload 骨架；伤害热路径只读静态 Map，零 DB 访问。
 *
 * <p>key = (sky_id << 16) | (element << 8) | scope；sky_id 9=夜晚伪天空。
 * 未配置/禁用的组合一律返回 1.0（不改变伤害）。
 */
@Slf4j
public final class WeatherElementManager {
    private static volatile Map<Integer, Double> multipliers = Collections.emptyMap();
    private static volatile boolean loaded = false;

    private WeatherElementManager() { }

    private static WeatherElementRuleMapper mapper() {
        return ServerManager.getApplicationContext().getBean(WeatherElementRuleMapper.class);
    }

    /** 启动/热更全量重读：DB → 不可变 Map → 原子替换。 */
    public static synchronized void reload() {
        Map<Integer, Double> next = new HashMap<>();
        try {
            List<WeatherElementRuleDO> rows = mapper().selectAll();
            for (WeatherElementRuleDO row : rows) {
                if (row == null || row.getSkyId() == null || row.getElement() == null
                        || row.getScope() == null || row.getMultiplier() == null) continue;
                if (row.getEnabled() != null && row.getEnabled() == 0) continue;
                double m = row.getMultiplier().doubleValue();
                if (m < 0.5 || m > 2.0) continue; // 脏行夹断，坏配置不改变伤害
                next.put(key(row.getSkyId(), row.getElement(), row.getScope()), m);
            }
            multipliers = Collections.unmodifiableMap(next);
            loaded = true;
            log.info("[WeatherElement] reloaded {} rules", next.size());
        } catch (Exception e) {
            // DB 未就绪/表不存在时保留旧快照，不阻断启动与战斗
            log.warn("[WeatherElement] reload skipped: {}", e.getMessage());
        }
    }

    public static void ensureLoaded() {
        if (!loaded) reload();
    }

    /** 查倍率：未命中/未加载返回 1.0。 */
    public static double multiplier(int skyId, Element element, int scope) {
        if (!loaded || element == null) return 1.0;
        Double m = multipliers.get(key(skyId, element.getValue(), scope));
        return m == null ? 1.0 : m;
    }

    /**
     * 按当前地图天气取倍率：优先具体天气(skyForMap)，再叠加夜晚伪天空(9)。
     * 两条都命中时相乘（如"雨夜雷系"=雨天×夜晚），并夹在 [0.5, 2.0]。
     */
    public static double multiplierForMap(int mapId, Element element, int scope) {
        if (!loaded || element == null) return 1.0;
        double m = 1.0;
        m *= multiplier(WeatherService.skyForMap(mapId), element, scope);
        if (WeatherService.isNight()) {
            m *= multiplier(9, element, scope);
        }
        return Math.max(0.5, Math.min(2.0, m));
    }

    private static int key(int skyId, int element, int scope) {
        return (skyId << 16) | (element << 8) | scope;
    }

    public static Map<Integer, Double> snapshot() {
        return multipliers;
    }
}
