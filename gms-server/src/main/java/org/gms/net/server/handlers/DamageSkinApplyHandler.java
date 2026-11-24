package org.gms.net.server.handlers;

import org.gms.client.Character;
import org.gms.client.Client;
import org.gms.client.DamageSkinInventory;
import org.gms.net.PacketHandler;
import org.gms.net.packet.InPacket;
import org.gms.util.PacketCreator;

/** 伤害皮肤应用（C→S 0x3746，int skinId）：仅允许应用已拥有皮肤。 */
public final class DamageSkinApplyHandler implements PacketHandler {
    private static final int OP_APPLY = 1;

    @Override
    public void handlePacket(InPacket p, Client c) {
        if (p.available() < 4) return;
        int skinId = p.readInt();
        Character chr = c.getPlayer();
        if (chr == null) return;
        DamageSkinInventory inv = chr.getDamageSkinInventory();
        int mesos = (int) Math.min(Integer.MAX_VALUE, Math.max(0, chr.getMeso()));
        if (!inv.ownsSkin(skinId)) {
            c.sendPacket(PacketCreator.damageSkinResult(OP_APPLY, false, skinId, mesos));
            return;
        }
        chr.setDamageSkin(skinId);
        // 立刻同步本人渲染 + 广播他人（DAMAGE_MONSTER 后续包也会带新 id）
        c.sendPacket(PacketCreator.damageSkin(skinId));
        c.sendPacket(PacketCreator.damageSkinResult(OP_APPLY, true, skinId, mesos));
        if (chr.getMap() != null)
            chr.getMap().broadcastMessage(PacketCreator.damageSkinBroadcast(chr.getId(), skinId));
    }

    @Override
    public boolean validateState(Client c) {
        return c != null && c.getPlayer() != null;
    }
}
