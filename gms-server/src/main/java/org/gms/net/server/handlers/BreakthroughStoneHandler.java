/*
 * BreakthroughStoneHandler — 突破石（配置 DB 化 2026-11-21）。
 * Wire: C->S 0x371B [byte action: 0=OPEN,1=USE][int itemId], S->C 0x371C snapshot.
 * 档位（道具/成功率/增量/时段）来自 WitchConfigManager（DB 权威，Web 可配，时段轮换）。
 * 严格 DB 语义：无生效档位时 USE 回失败包、不消耗任何道具。
 */
package org.gms.net.server.handlers;

import org.gms.client.Character;
import org.gms.client.Client;
import org.gms.constants.inventory.ItemConstants;
import org.gms.client.inventory.manipulator.InventoryManipulator;
import org.gms.dao.entity.BreakthroughTierDO;
import org.gms.net.PacketHandler;
import org.gms.net.packet.InPacket;
import org.gms.server.witch.WitchConfigManager;
import org.gms.util.PacketCreator;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.concurrent.ThreadLocalRandom;

public final class BreakthroughStoneHandler implements PacketHandler {
    private static final Logger log = LoggerFactory.getLogger(BreakthroughStoneHandler.class);
    private static final int REQ_OPEN = 0, REQ_USE = 1;

    @Override
    public void handlePacket(InPacket p, Client c) {
        WitchConfigManager.ensureLoaded();
        final Character player = c.getPlayer();
        if (player == null || p.available() <= 0) return;
        final int action = p.readByte();

        if (action == REQ_USE) {
            if (p.available() < 4) return;
            final int itemId = p.readInt();
            final BreakthroughTierDO tier = WitchConfigManager.find(
                    itemId, id -> player.countItem(id) > 0);
            if (tier == null || tier.getItemId() == null || tier.getSuccessRate() == null || tier.getDelta() == null) {
                c.sendPacket(PacketCreator.breakthroughStoneResult(false, player.getDamage(),
                        player.getDamage(), 0));
                log.info("[BreakthroughStone] {} use rejected: no active tier (strict DB)", player.getName());
                return;
            }
            int ti = tier.getItemId();
            InventoryManipulator.removeById(c, ItemConstants.getInventoryType(ti), ti, 1, false, true);

            final long before = player.getDamage();
            final boolean success = ThreadLocalRandom.current().nextInt(100) < tier.getSuccessRate();
            final long after = success ? before + tier.getDelta() : before;
            if (success) player.gainLimitBreak(tier.getDelta()); // 内部 clamp + 0x3730 同步

            c.sendPacket(PacketCreator.breakthroughStoneResult(success, before, after, player.countItem(ti)));
            log.info("[BreakthroughStone] {} stone={} success={} {}->{}",
                    player.getName(), ti, success, before, after);
            return;
        }

        c.sendPacket(PacketCreator.breakthroughStoneState(player.getDamage(), totalStones(player)));
    }

    private static int totalStones(Character player) {
        int n = 0;
        for (BreakthroughTierDO t : WitchConfigManager.tiers())
            if (t.getItemId() != null) n += player.countItem(t.getItemId());
        return n;
    }

    @Override
    public boolean validateState(Client c) {
        return true;
    }
}
