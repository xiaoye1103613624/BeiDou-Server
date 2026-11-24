/*
 * WeaponTintHandler — ColorPrism actions (native port 2026-11-18), adapted to BeiDou-Server_s9.
 * All tint state lives in TintStore (in-memory; no DB columns required before operator applies SQL).
 * Actions: 0 snapshot, 1 apply, 2 restore, 3 applyLook, 4 restoreLook, 5 applySkill, 6 restoreSkill.
 * HUE is SIGNED (short): positive = rotate, negative = absolute -(degrees+1). Never mask to 0xFFFF.
 */
package org.gms.net.server.handlers;

import org.gms.client.Character;
import org.gms.client.Client;
import org.gms.client.Skill;
import org.gms.client.SkillFactory;
import org.gms.client.inventory.Equip;
import org.gms.client.inventory.Inventory;
import org.gms.client.inventory.InventoryType;
import org.gms.client.inventory.Item;
import org.gms.client.inventory.manipulator.InventoryManipulator;
import org.gms.net.PacketHandler;
import org.gms.net.packet.InPacket;
import org.gms.server.ColorPrismPackets;
import org.gms.server.TintStore;

public final class WeaponTintHandler implements PacketHandler {
    private static final int COLORING_PRISM = 5782000;
    private static final int COLOR_RESTORE = 5783000;
    private static final int LAYER_EFFECTS = 1;

    @Override
    public void handlePacket(InPacket p, Client c) {
        final Character player = c.getPlayer();
        if (player == null || p.available() < 1) return;
        final byte action = p.readByte();
        switch (action) {
            case 0 -> player.sendPacket(ColorPrismPackets.snapshot(player));
            case 1 -> {
                if (p.available() < 1 + 2 + 4 + 2 + 1 + 1 + 2 + 1) return;
                Target t = readTarget(p);
                int hue = p.readShort();
                int chroma = p.readByte();
                int bright = p.readByte();
                short prismPos = p.readShort();
                int layer = p.readByte();
                if (!valid(hue, chroma, bright)) return;
                apply(player, c, t, hue, chroma, bright, prismPos, layer, false);
            }
            case 2 -> {
                if (p.available() < 1 + 2 + 4 + 2 + 1) return;
                Target t = readTarget(p);
                short prismPos = p.readShort();
                int layer = p.readByte();
                apply(player, c, t, 0, 0, 0, prismPos, layer, true);
            }
            case 3 -> {
                if (p.available() < 1 + 2 + 1 + 1 + 2) return;
                int kind = p.readByte();
                int hue = p.readShort();
                int chroma = p.readByte();
                int bright = p.readByte();
                short prismPos = p.readShort();
                if (!valid(hue, chroma, bright) || !isLook(kind)) return;
                applyLook(player, c, kind, hue, chroma, bright, prismPos, false);
            }
            case 4 -> {
                if (p.available() < 1 + 2) return;
                int kind = p.readByte();
                short prismPos = p.readShort();
                if (!isLook(kind)) return;
                applyLook(player, c, kind, 0, 0, 0, prismPos, true);
            }
            case 5 -> {
                if (p.available() < 4 + 2 + 1 + 1 + 2) return;
                int skillId = p.readInt();
                int hue = p.readShort();
                int chroma = p.readByte();
                int bright = p.readByte();
                short prismPos = p.readShort();
                if (!valid(hue, chroma, bright)) return;
                applySkill(player, c, skillId, hue, chroma, bright, prismPos, false);
            }
            case 6 -> {
                if (p.available() < 4 + 2) return;
                int skillId = p.readInt();
                short prismPos = p.readShort();
                applySkill(player, c, skillId, 0, 0, 0, prismPos, true);
            }
            default -> { }
        }
    }

    private record Target(byte invType, short invPos, int itemId) {}
    private static Target readTarget(InPacket p) {
        return new Target(p.readByte(), p.readShort(), p.readInt());
    }

    private static boolean valid(int hue, int chroma, int bright) {
        boolean hueOk = (hue >= 0 && hue <= 359) || (hue >= -360 && hue <= -1);
        return hueOk && chroma >= -100 && chroma <= 100 && bright >= -100 && bright <= 100;
    }

    private static boolean isLook(int kind) {
        return kind == TintStore.TINT_KEY_HAIR || kind == TintStore.TINT_KEY_FACE
                || kind == TintStore.TINT_KEY_SKIN;
    }

    private void apply(Character player, Client c, Target t, int hue, int chroma, int bright,
                       short prismPos, int layer, boolean restore) {
        // Resolve target item (re-derive from inventory, never trust client type byte for worn items).
        InventoryType type = t.invPos() < 0 ? InventoryType.EQUIPPED : InventoryType.getByType(t.invType());
        if (type == null) { fail(player, "That item can't be dyed."); return; }
        Inventory inv = player.getInventory(type);
        inv.lockInventory();
        Item item;
        try { item = inv.getItem(t.invPos()); }
        finally { inv.unlockInventory(); }
        if (item == null || item.getItemId() != t.itemId()) { fail(player, "That item can't be dyed."); return; }

        int key = (layer == LAYER_EFFECTS && t.itemId() < 5010000)
                ? t.itemId() + TintStore.TINT_KEY_EFFECT_BIAS : t.itemId();
        if (restore && !TintStore.get().has(player.getId(), key)) {
            fail(player, ColorPrismPackets.RESULT_NOT_TINTED, "Already its original color."); return;
        }
        int needed = restore ? COLOR_RESTORE : COLORING_PRISM;
        short slot = findItem(player, needed, prismPos);
        if (slot == 0) { fail(player, ColorPrismPackets.RESULT_NO_ITEM, "You don't have the prism."); return; }

        if (restore) TintStore.get().clear(player.getId(), key);
        else TintStore.get().set(player.getId(), key, hue, chroma, bright);
        InventoryManipulator.removeFromSlot(c, InventoryType.CASH, slot, (short) 1, false);
        succeed(player);
    }

    private void applyLook(Character player, Client c, int kind, int hue, int chroma, int bright,
                           short prismPos, boolean restore) {
        if (restore && !TintStore.get().has(player.getId(), kind)) {
            fail(player, ColorPrismPackets.RESULT_NOT_TINTED, "Already its original color."); return;
        }
        int needed = restore ? COLOR_RESTORE : COLORING_PRISM;
        short slot = findItem(player, needed, prismPos);
        if (slot == 0) { fail(player, ColorPrismPackets.RESULT_NO_ITEM, "You don't have the prism."); return; }
        if (restore) TintStore.get().clear(player.getId(), kind);
        else TintStore.get().set(player.getId(), kind, hue, chroma, bright);
        InventoryManipulator.removeFromSlot(c, InventoryType.CASH, slot, (short) 1, false);
        succeed(player);
    }

    private void applySkill(Character player, Client c, int skillId, int hue, int chroma, int bright,
                            short prismPos, boolean restore) {
        Skill skill = SkillFactory.getSkill(skillId);
        if (skill == null || player.getSkillLevel(skill) <= 0) {
            fail(player, "You haven't learned that skill."); return;
        }
        int key = skillId + TintStore.TINT_KEY_SKILL_BIAS;
        if (restore && !TintStore.get().has(player.getId(), key)) {
            fail(player, ColorPrismPackets.RESULT_NOT_TINTED, "Already its original color."); return;
        }
        int needed = restore ? COLOR_RESTORE : COLORING_PRISM;
        short slot = findItem(player, needed, prismPos);
        if (slot == 0) { fail(player, ColorPrismPackets.RESULT_NO_ITEM, "You don't have the prism."); return; }
        if (restore) TintStore.get().clear(player.getId(), key);
        else TintStore.get().set(player.getId(), key, hue, chroma, bright);
        InventoryManipulator.removeFromSlot(c, InventoryType.CASH, slot, (short) 1, false);
        succeed(player);
    }

    private static short findItem(Character player, int itemId, short hintPos) {
        Inventory cash = player.getInventory(InventoryType.CASH);
        cash.lockInventory();
        try {
            if (hintPos > 0) {
                Item at = cash.getItem(hintPos);
                if (at != null && at.getItemId() == itemId) return hintPos;
            }
            for (Item item : cash.list())
                if (item.getItemId() == itemId) return item.getPosition();
        } finally { cash.unlockInventory(); }
        return 0;
    }

    private void succeed(Character player) {
        player.sendPacket(ColorPrismPackets.result(ColorPrismPackets.RESULT_OK, null));
        player.sendPacket(ColorPrismPackets.snapshot(player));
        // 全图广播：每个在场角色的染色表发给地图所有人（他人也能看到颜色）。
        var table = ColorPrismPackets.remoteTable(player.getId());
        for (Character other : player.getMap().getCharacters())
            other.sendPacket(table);
    }

    private void fail(Character player, byte code, String message) {
        player.sendPacket(ColorPrismPackets.result(code, message));
        player.sendPacket(ColorPrismPackets.snapshot(player));
        player.dropMessage(1, message);
    }

    private void fail(Character player, String message) {
        fail(player, ColorPrismPackets.RESULT_FAILED, message);
    }

    @Override
    public boolean validateState(Client c) { return true; }
}


