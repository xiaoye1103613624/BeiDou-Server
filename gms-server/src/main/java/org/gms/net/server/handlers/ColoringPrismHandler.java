/*
 * ColoringPrismHandler - 0x11D C->S handler for the full Color Prism target space.
 * tintKey: itemId / itemId+10M / 1,2,3 / skillId+30M.
 * action 0 REQUEST; 1 CONFIRM(int tintKey,int hue,int chroma,int bright,short prismPos,byte layer);
 * 2 CLEAR(int tintKey,short prismPos,byte layer). Identity/clear consumes no prism.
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
import org.gms.server.coloring.ColoringPrismDye;
import org.gms.server.coloring.ColoringPrismPackets;
import org.gms.server.coloring.ColoringPrismStorage;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.List;

public final class ColoringPrismHandler implements PacketHandler {
    private static final Logger log = LoggerFactory.getLogger(ColoringPrismHandler.class);

    public static final byte ACTION_REQUEST = 0;
    public static final byte ACTION_CONFIRM = 1;
    public static final byte ACTION_CLEAR = 2;

    private static final int PRISM_ITEM = 5782000;
    private static final int EFFECT_BIAS = 10000000;
    private static final int SKILL_BIAS = 30000000;

    @Override
    public void handlePacket(InPacket p, Client c) {
        final Character player = c.getPlayer();
        if (player == null || p.available() < 1) return;
        final byte action = p.readByte();
        switch (action) {
            case ACTION_REQUEST -> player.sendPacket(ColoringPrismPackets.dyeList(player.getId()));
            case ACTION_CONFIRM -> {
                if (p.available() < 4 + 4 + 4 + 4 + 2 + 1) return;
                final int tintKey = p.readInt();
                final int hue = p.readInt();
                final int chroma = p.readInt();
                final int bright = p.readInt();
                final short prismPos = p.readShort();
                final byte layer = p.readByte();
                confirm(player, c, tintKey, hue, chroma, bright, prismPos, layer);
            }
            case ACTION_CLEAR -> {
                if (p.available() < 4 + 2 + 1) return;
                final int tintKey = p.readInt();
                final short prismPos = p.readShort();
                final byte layer = p.readByte();
                clear(player, tintKey);
            }
            default -> { }
        }
    }

    private void confirm(Character player, Client c, int tintKey, int hue, int chroma, int bright,
                         short prismPos, byte layer) {
        if (!validTint(hue, chroma, bright)) {
            log.warn("[ColoringPrism] CONFIRM rejected: invalid tint char={} key={} h={} c={} b={}",
                    player.getId(), tintKey, hue, chroma, bright);
            return;
        }
        if (!isValidTarget(player, tintKey)) {
            log.warn("[ColoringPrism] CONFIRM rejected: invalid target char={} key={}", player.getId(), tintKey);
            return;
        }
        final boolean identity = hue == 0 && chroma == 0 && bright == 0;
        final ColoringPrismDye dye = new ColoringPrismDye(player.getId(), tintKey, hue, chroma, bright);
        // 与 coloring-prism2 INTEGRATION.md:1210-1214 一致：每次 OK 都消耗一枚棱镜，
        // 包括把已染色项归零还原；只有 CLEAR(action=2) 不消耗。
        short prism = findPrism(player, prismPos);
        if (prism == 0) {
            player.dropMessage(1, "You need a Coloring Prism (5782000).");
            player.sendPacket(ColoringPrismPackets.dyeList(player.getId()));
            return;
        }
        InventoryManipulator.removeFromSlot(c, InventoryType.CASH, prism, (short) 1, false);

        if (identity) ColoringPrismStorage.get().delete(player.getId(), tintKey);
        else ColoringPrismStorage.get().upsert(dye);
        log.info("[ColoringPrism] {} char={} key={} h={} c={} b={} layer={}",
                identity ? "CLEAR" : "CONFIRM", player.getId(), tintKey, hue, chroma, bright, layer);

        broadcast(player, dye);
    }

    private void clear(Character player, int tintKey) {
        if (!isValidTarget(player, tintKey)) return;
        ColoringPrismStorage.get().delete(player.getId(), tintKey);
        log.info("[ColoringPrism] CLEAR char={} key={}", player.getId(), tintKey);
        broadcast(player, null);
    }

    private static void broadcast(Character player, ColoringPrismDye dye) {
        player.sendPacket(ColoringPrismPackets.dyeList(player.getId()));
        List<ColoringPrismDye> merge = dye == null ? null : List.of(dye);
        player.getMap().broadcastMessage(player,
                merge == null ? ColoringPrismPackets.dyeMerge(player.getId())
                        : ColoringPrismPackets.dyeMerge(player.getId(), merge), false);
    }

    private static boolean hasTint(int charId, int tintKey) {
        for (ColoringPrismDye d : ColoringPrismStorage.get().loadByCharacter(charId))
            if (d.tintKey() == tintKey) return true;
        return false;
    }

    private static short findPrism(Character player, short hintPos) {
        Inventory cash = player.getInventory(InventoryType.CASH);
        cash.lockInventory();
        try {
            if (hintPos > 0) {
                Item at = cash.getItem(hintPos);
                if (at != null && at.getItemId() == PRISM_ITEM) return hintPos;
            }
            for (Item item : cash.list())
                if (item.getItemId() == PRISM_ITEM) return item.getPosition();
        } finally {
            cash.unlockInventory();
        }
        return 0;
    }

    /** 校验目标确实属于该角色：背包/装备槽持有、角色自身外观或已学技能。 */
    private static boolean isValidTarget(Character player, int key) {
        if (ColoringPrismStorage.isLook(key)) return true;
        if (ColoringPrismStorage.isSkill(key)) {
            Skill skill = SkillFactory.getSkill(key - SKILL_BIAS);
            return skill != null && player.getSkillLevel(skill) > 0;
        }
        if (ColoringPrismStorage.isEffect(key)) {
            return ownsItem(player, key - EFFECT_BIAS, true);
        }
        if (key >= 5010000 && key <= 5019999) {
            return ownsItem(player, key, true);
        }
        return ownsItem(player, key, false);
    }

    private static boolean ownsItem(Character player, int itemId, boolean allowCash) {
        for (InventoryType type : InventoryType.values()) {
            if (type == InventoryType.EQUIPPED || type == InventoryType.EQUIP || (allowCash && type == InventoryType.CASH)) {
                Inventory inv = player.getInventory(type);
                inv.lockInventory();
                try {
                    for (Item item : inv.list()) {
                        if (item == null || item.getItemId() != itemId) continue;
                        if (type == InventoryType.CASH) return true; // 现金特效道具
                        if (item instanceof Equip) return true;     // 任意装备（不设 isCash 门槛）
                    }
                } finally {
                    inv.unlockInventory();
                }
            }
        }
        return false;
    }

    private static boolean validTint(int hue, int chroma, int bright) {
        boolean hueOk = (hue >= 0 && hue <= 359) || (hue >= -360 && hue <= -1);
        return hueOk && chroma >= -100 && chroma <= 100 && bright >= -100 && bright <= 100;
    }

    @Override
    public boolean validateState(Client c) {
        return true;
    }
}
