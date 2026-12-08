package org.gms.service.asset;

import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 远程图标 provider 轻量熔断器。
 * <p>
 * 连续失败达到阈值后，短时间内直接跳过该 provider，避免批量补齐时
 * 每个 id 都吃 15s 超时、把日志与线程打满。成功一次即重置。
 * 纯内存，进程重启即复位，属可接受降级。
 */
@Component
public class RemoteFailureBreaker {
    private static final int FAIL_THRESHOLD = 5;
    private static final long OPEN_MS = 60_000L;

    private static final class State {
        private int consecutiveFails;
        private volatile long openUntil;
    }

    private final Map<String, State> states = new ConcurrentHashMap<>();

    /** 熔断期内返回 false，调用方应直接放弃本次远程请求。 */
    public boolean allow(String provider) {
        State s = states.computeIfAbsent(provider, k -> new State());
        if (s.openUntil > 0) {
            if (Instant.now().toEpochMilli() < s.openUntil) {
                return false;
            }
            s.openUntil = 0;
            s.consecutiveFails = 0; // 半开：放行一次探测
        }
        return true;
    }

    public void recordSuccess(String provider) {
        State s = states.computeIfAbsent(provider, k -> new State());
        s.consecutiveFails = 0;
        s.openUntil = 0;
    }

    public void recordFailure(String provider) {
        State s = states.computeIfAbsent(provider, k -> new State());
        int n = ++s.consecutiveFails;
        if (n >= FAIL_THRESHOLD) {
            s.openUntil = Instant.now().toEpochMilli() + OPEN_MS;
        }
    }
}
