/*
    This file is part of a Maple Story Server and is redistributed under the
    licence below
    s9 port (2026-11-18): package org.gms.*, removed optional debuff/nocturnal
    layers (WeatherDebuff.refreshAll / NocturnalMobService.refreshWorld).
*/
package org.gms.net.server.task;

import org.gms.net.server.world.World;
import org.gms.server.weather.WeatherPackets;
import org.gms.server.weather.WeatherService;

/**
 * Keeps every client in the world looking at the same sky.
 *
 * <p>Two jobs: re-roll weather when due, and re-broadcast so client clocks cannot drift.
 * The day/night phase needs no ticking (pure function of wall time). Runs on the shared
 * TimerManager pool, so it stays cheap: no I/O, no lock held, guarded per-player sends.
 */
public class WeatherTask extends BaseTask implements Runnable {

    /** Broadcast period. Also the granularity at which a due weather roll is noticed. */
    public static final long INTERVAL_MS = 60L * 1000L;

    public WeatherTask(World world) {
        super(world);
    }

    @Override
    public void run() {
        if (wserv == null || wserv.getPlayerStorage() == null) {
            return;
        }
        boolean changed = WeatherService.rollIfDue();
        WeatherPackets.broadcast(wserv, false);
        if (changed) {
            log.debug("World {} weather -> {}", wserv.getId(),
                    WeatherService.skyName(WeatherService.currentSky()));
        }
    }

    private static final org.slf4j.Logger log = org.slf4j.LoggerFactory.getLogger(WeatherTask.class);
}
