/*
 * DailyCheckinHandler — 28-day check-in (native port 2026-11-18).
 * Wire: C->S 0x3717 [byte action: 0=OPEN, 1=CLAIM][byte day], S->C 0x3718 snapshot.
 * State lives in DailyCheckinStore (standalone table, memory fallback) — Character storage untouched.
 */
package org.gms.net.server.handlers;

import org.gms.client.Character;
import org.gms.client.Client;
import org.gms.net.PacketHandler;
import org.gms.net.packet.InPacket;
import org.gms.server.DailyCheckinRewards;
import org.gms.server.DailyCheckinStore;
import org.gms.util.PacketCreator;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class DailyCheckinHandler implements PacketHandler {
    private static final Logger log = LoggerFactory.getLogger(DailyCheckinHandler.class);
    private static final int REQ_OPEN = 0, REQ_CLAIM = 1;

    @Override
    public void handlePacket(InPacket p, Client c) {
        final Character player = c.getPlayer();
        if (player == null) return;
        if (p.available() <= 0) return;
        final int action = p.readByte();
        if (player.getLevel() < DailyCheckinRewards.MIN_LEVEL) return;

        DailyCheckinStore.State st = DailyCheckinStore.get().get(player.getId());
        int claimable = st.claimableNow();
        int justClaimed = 0;
        try {
            if (action == REQ_CLAIM && p.available() >= 1) {
                final int day = p.readByte();
                if (claimable >= 1 && day == claimable) {
                    if (DailyCheckinRewards.grantDay(c, day)) {
                        st.applyClaim(day);
                        DailyCheckinStore.get().save(player.getId(), st);
                        justClaimed = day;
                        claimable = 0;
                        log.info("[DailyCheckin] {} claimed day {}", player.getName(), day);
                    }
                } else {
                    log.info("[DailyCheckin] {} claim rejected day={} claimable={}",
                            player.getName(), day, claimable);
                }
            }
        } catch (Exception e) {
            log.warn("[DailyCheckin] action={} threw", action, e);
        }

        final int viewDay = claimable >= 1 ? claimable : st.day;
        c.sendPacket(PacketCreator.dailyCheckinSnapshot(viewDay, st.claimedMask, justClaimed));
    }

    @Override
    public boolean validateState(Client c) {
        return true;
    }
}
