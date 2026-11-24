package org.gms.server.witch;

import org.gms.server.TimerManager;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.concurrent.ScheduledFuture;

/**
 * 魔女森林配置时段轮换定时器：按 xy_witch_activity_config.cycle_minutes 定期 reload。
 * 照 WeatherTask + World.java:280 的 TimerManager.register() 注册方式。
 * 时段切换（奖项/档位生效窗口）由 reload() 内部的 LocalTime 过滤实现，本任务只负责周期性重读。
 */
public final class WitchRotationTask {
    private static final Logger log = LoggerFactory.getLogger(WitchRotationTask.class);
    private static ScheduledFuture<?> scheduled = null;

    private WitchRotationTask() { }

    /** 注册/重建定时器。web 改 cycle_minutes 后调本方法可让新周期生效。 */
    public static synchronized void register() {
        long interval = WitchConfigManager.rotationIntervalMillis();
        if (scheduled != null && !scheduled.isCancelled()) scheduled.cancel(false);
        scheduled = TimerManager.getInstance().register(WitchConfigManager::reload, interval, interval);
        log.info("[WitchConfig] rotation timer registered, interval={}ms", interval);
    }
}
