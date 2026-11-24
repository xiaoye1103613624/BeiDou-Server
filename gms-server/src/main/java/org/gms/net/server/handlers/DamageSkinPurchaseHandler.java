package org.gms.net.server.handlers;

import lombok.extern.slf4j.Slf4j;
import org.gms.client.Character;
import org.gms.client.Client;
import org.gms.client.DamageSkinCatalog;
import org.gms.client.DamageSkinInventory;
import org.gms.net.PacketHandler;
import org.gms.net.packet.InPacket;
import org.gms.util.PacketCreator;

/** 伤害皮肤购买（C→S 0x3747，int skinId）：游戏币购买，catalog 价格 DB 权威。 */
@Slf4j
public final class DamageSkinPurchaseHandler implements PacketHandler {
    private static final int OP_PURCHASE = 2;

    @Override
    public void handlePacket(InPacket p, Client c) {
        if (p.available() < 4) return;
        int skinId = p.readInt();
        Character chr = c.getPlayer();
        if (chr == null) return;
        long curMesos = chr.getMeso();
        int mesosPkt = (int) Math.min(Integer.MAX_VALUE, Math.max(0, curMesos));
        DamageSkinCatalog.loadOrSeed();
        long price = DamageSkinCatalog.getPrice(skinId);
        if (skinId == DamageSkinInventory.DEFAULT_SKIN_ID || price < 0
                || chr.getDamageSkinInventory().ownsSkin(skinId) || curMesos < price) {
            c.sendPacket(PacketCreator.damageSkinResult(OP_PURCHASE, false, skinId, mesosPkt));
            return;
        }
        int priceI = (int) Math.min(Integer.MAX_VALUE, price);
        if (!chr.getDamageSkinInventory().addSkin(chr.getId(), skinId)) {
            c.sendPacket(PacketCreator.damageSkinResult(OP_PURCHASE, false, skinId, mesosPkt));
            return;
        }
        chr.gainMeso(-priceI, true);
        c.sendPacket(PacketCreator.damageSkinResult(OP_PURCHASE, true, skinId,
                (int) Math.min(Integer.MAX_VALUE, Math.max(0, chr.getMeso()))));
        c.sendPacket(PacketCreator.damageSkinInventory(chr));
        log.info("[damage-skin] chr {} purchased skin {}", chr.getId(), skinId);
    }

    @Override
    public boolean validateState(Client c) {
        return c != null && c.getPlayer() != null;
    }
}
