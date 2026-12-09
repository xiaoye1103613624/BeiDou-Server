package org.gms.service;

import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 图标强制刷新节流（服务端兜底防恶意强刷）。
 * <p>
 * 同一 (category,id) 的 force 请求 5 分钟内只允许一次真实重拉（提图/CDN），
 * 其余直接拒绝。assetHub 的「强制刷新」按钮也受此限，防管理员误连点。
 * 纯内存、进程重启复位；正常补齐（force=false）不经过此门。
 */
@Component
public class IconForceThrottle {
    private static final long WINDOW_MS = 5L * 60 * 1000;

    private final Map<String, Long> lastForceAt = new ConcurrentHashMap<>();

    /** 是否放行本次 force；放行时记录时间戳。 */
    public boolean allow(String category, int objectId) {
        String key = normalize(category) + ":" + objectId;
        long now = Instant.now().toEpochMilli();
        Long prev = lastForceAt.get(key);
        if (prev != null && now - prev < WINDOW_MS) {
            return false;
        }
        lastForceAt.put(key, now);
        // 顺手清理过期项，避免无界增长
        if (lastForceAt.size() > 4096) {
            lastForceAt.entrySet().removeIf(e -> now - e.getValue() >= WINDOW_MS);
        }
        return true;
    }

    private static String normalize(String category) {
        return category == null ? "item" : category.trim().toLowerCase(java.util.Locale.ROOT);
    }
}
