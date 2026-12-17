package org.gms.net.server.handlers;

import lombok.extern.slf4j.Slf4j;
import org.gms.client.Character;
import org.gms.client.Client;
import org.gms.client.SkinColor;
import org.gms.client.Stat;
import org.gms.client.inventory.InventoryType;
import org.gms.net.PacketHandler;
import org.gms.net.packet.InPacket;
import org.gms.server.beauty.BeautyConfig;
import org.gms.server.beauty.BeautyData;
import org.gms.server.beauty.BeautyStorage;
import org.gms.util.PacketCreator;

import java.util.List;

/** 美容院（C→S 0x174）：byte action(0 REQ/1 SAVE/2 APPLY/3 DELETE/4 UNLOCK) + 载荷。 */
@Slf4j
public final class BeautyHandler implements PacketHandler {
    private static final int ACTION_REQUEST = 0, ACTION_SAVE = 1, ACTION_APPLY = 2,
            ACTION_DELETE = 3, ACTION_UNLOCK = 4;
    private static final int TYPE_HAIR = 0, TYPE_FACE = 1, TYPE_SKIN = 2;
    // 槽位容量改为服务端动态配置（默认 60，硬上限 60），不再写死 6。
    private static int slotCount() { return BeautyConfig.capacity(); }
    private static final int BEAUTY_ITEM_ID = 5920000;

    @Override
    public void handlePacket(InPacket p, Client c) {
        Character chr = c.getPlayer();
        if (chr == null || p.available() < 1) return;
        int action = p.readByte();
        switch (action) {
            case ACTION_REQUEST -> sendData(c, chr);
            case ACTION_SAVE -> {
                if (p.available() < 2) return;
                int slot = p.readByte(), type = p.readByte();
                handleSave(chr, slot, type); sendData(c, chr);
            }
            case ACTION_APPLY -> {
                if (p.available() < 2) return;
                int slot = p.readByte(), type = p.readByte();
                handleApply(chr, slot, type); sendData(c, chr);
            }
            case ACTION_DELETE -> {
                if (p.available() < 2) return;
                int slot = p.readByte(), type = p.readByte();
                BeautyStorage.delete(chr.getId(), slot, type); sendData(c, chr);
            }
            case ACTION_UNLOCK -> {
                if (p.available() < 2) return;
                int itemPos = p.readShort();
                handleUnlock(c, chr, itemPos); sendData(c, chr);
            }
            default -> { }
        }
    }

    private void sendData(Client c, Character chr) {
        int unlocked = BeautyStorage.getUnlockedSlots(chr.getId());
        List<BeautyData> rows = BeautyStorage.loadAll(chr.getId());
        c.sendPacket(PacketCreator.beautyData(unlocked, rows));
    }

    private void handleUnlock(Client c, Character chr, int itemPos) {
        int unlocked = BeautyStorage.getUnlockedSlots(chr.getId());
        if (unlocked < slotCount()) {
            org.gms.client.inventory.Item item =
                    chr.getInventory(InventoryType.CASH).getItem((short) itemPos);
            if (item != null && item.getItemId() == BEAUTY_ITEM_ID) {
                org.gms.client.inventory.manipulator.InventoryManipulator.removeFromSlot(
                        c, InventoryType.CASH, (short) itemPos, (short) 1, false);
                BeautyStorage.setUnlockedSlots(chr.getId(), unlocked + 1);
            }
        }
    }

    private void handleSave(Character chr, int slot, int type) {
        // 方案B（默认显示当前造型）：空槽可直接保存，校验容量而非解锁数；解锁道具仅控制额外槽位展示。
        if (!isValid(slot, type) || slot >= BeautyConfig.capacity()) return;
        org.gms.client.inventory.Inventory equipped = chr.getInventory(InventoryType.EQUIPPED);
        BeautyData data = new BeautyData(chr.getId(), slot, type, chr.getGender(),
                chr.getSkinColor().getId(), chr.getHair(), chr.getFace(),
                equippedId(equipped, -1), equippedId(equipped, -5), equippedId(equipped, -6),
                equippedId(equipped, -7), equippedId(equipped, -11), equippedId(equipped, -111));
        BeautyStorage.save(data);
    }

    private void handleApply(Character chr, int slot, int type) {
        if (!isValid(slot, type)) return;
        for (BeautyData d : BeautyStorage.loadAll(chr.getId())) {
            if (d.slot() == slot && d.type() == type) {
                if (type == TYPE_HAIR) {
                    chr.setHair(d.hair()); chr.updateSingleStat(Stat.HAIR, d.hair());
                } else if (type == TYPE_FACE) {
                    chr.setFace(d.face()); chr.updateSingleStat(Stat.FACE, d.face());
                } else {
                    SkinColor sc = SkinColor.getById(d.skin());
                    if (sc != null) { chr.setSkinColor(sc); chr.updateSingleStat(Stat.SKIN, d.skin()); }
                }
                chr.equipChanged();
                return;
            }
        }
    }

    private static boolean isValid(int slot, int type) {
        return slot >= 0 && slot < slotCount()
                && (type == TYPE_HAIR || type == TYPE_FACE || type == TYPE_SKIN);
    }

    private static int equippedId(org.gms.client.inventory.Inventory equipped, int slot) {
        if (equipped == null) return 0;
        org.gms.client.inventory.Item item = equipped.getItem((short) slot);
        return item == null ? 0 : item.getItemId();
    }

    @Override
    public boolean validateState(Client c) { return c != null && c.getPlayer() != null; }
}
