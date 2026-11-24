/*
 * ColoringPrismHandler — 七彩棱镜 C→S 动作处理（中文包，RecvOpcode.COLORING_PRISM_ACTION 0x11D）。
 *
 * 包体逐字遵守实现指南 §3.4：
 *   byte action
 *     0 REQUEST — 无 body，回 DYE_LIST。
 *     1 CONFIRM — byte invType(有符号，-1=已穿戴), short slot, int itemId,
 *                 int hueBits, int satBits, int lightBits。
 *     2 CLEAR   — byte invType, short slot, int itemId。
 * float 位用 Float.intBitsToFloat 还原（指南 §4.2）；hue∈[-180,180]、sat/light∈[-1,1] 限幅（§3.5）。
 *
 * 校验链（§3.5）：品类(104/105/106/110/170) + 现金装备 + 槽位归属 + itemId 一致。
 * 已穿戴槽 slot<0 → invType 必须为 -1（EQUIPPED），服务端以 slot 为准重取装备，不信客户端类型字节。
 * 成功后：本人 DYE_LIST + 同图他人 DYE_MERGE(charId, singleton)（broadcastMessage(..., false) 排除自己）。
 * 近零 HSL → 当清除处理（删库）。
 *
 * 分级日志：INFO 记录确认/清除的业务里程碑；WARN 记录拒绝原因；无临时 DEBUG 打印。
 */
package org.gms.net.server.handlers;

import org.gms.client.Character;
import org.gms.client.Client;
import org.gms.client.inventory.Equip;
import org.gms.client.inventory.Inventory;
import org.gms.client.inventory.InventoryType;
import org.gms.client.inventory.Item;
import org.gms.net.PacketHandler;
import org.gms.net.packet.InPacket;
import org.gms.server.coloring.ColoringPrismDye;
import org.gms.server.coloring.ColoringPrismPackets;
import org.gms.server.coloring.ColoringPrismStorage;
import org.gms.util.DatabaseConnection;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;

public final class ColoringPrismHandler implements PacketHandler {
    private static final Logger log = LoggerFactory.getLogger(ColoringPrismHandler.class);

    public static final byte ACTION_REQUEST = 0;
    public static final byte ACTION_CONFIRM = 1;
    public static final byte ACTION_CLEAR = 2;

    private static final int MAX_ENTRIES = 256;

    @Override
    public void handlePacket(InPacket p, Client c) {
        final Character player = c.getPlayer();
        if (player == null || p.available() < 1) return;
        final byte action = p.readByte();
        switch (action) {
            case ACTION_REQUEST -> player.sendPacket(ColoringPrismPackets.dyeList(player.getId()));
            case ACTION_CONFIRM -> {
                // action(1) + invType(1) + slot(2) + itemId(4) + hue/sat/light bits(12)
                if (p.available() < 1 + 2 + 4 + 4 + 4 + 4) return;
                final byte invType = p.readByte();          // 有符号：-1 = 已穿戴
                final short slot = p.readShort();
                final int itemId = p.readInt();
                final float hue = bits(p.readInt());
                final float sat = bits(p.readInt());
                final float light = bits(p.readInt());
                confirm(player, invType, slot, itemId, hue, sat, light);
            }
            case ACTION_CLEAR -> {
                // action(1) + invType(1) + slot(2) + itemId(4)
                if (p.available() < 1 + 2 + 4) return;
                final byte invType = p.readByte();
                final short slot = p.readShort();
                final int itemId = p.readInt();
                clear(player, invType, slot, itemId);
            }
            default -> { /* 未知 action 忽略，避免越界读 */ }
        }
    }

    /** CONFIRM：校验 → 解析背包实例主键 → clamp → upsert/删除 → 回本人 + 广播他人。 */
    private void confirm(Character player, byte invType, short slot, int itemId,
                         float hue, float sat, float light) {
        final Item item = resolveOwnedItem(player, invType, slot, itemId);
        if (item == null) {
            log.warn("[ColoringPrism] CONFIRM rejected: item not found/owned char={} invType={} slot={} itemId={}",
                    player.getId(), invType, slot, itemId);
            return;
        }
        if (!isDyeable(itemId)) {
            log.warn("[ColoringPrism] CONFIRM rejected: category not dyeable char={} itemId={}",
                    player.getId(), itemId);
            return;
        }

        final float h = clamp(hue, -180f, 180f);
        final float s = clamp(sat, -1f, 1f);
        final float l = clamp(light, -1f, 1f);
        final ColoringPrismDye dye = new ColoringPrismDye(
                resolveInventoryItemId(player.getId(), invType, slot, itemId),
                player.getId(), itemId, h, s, l);

        if (dye.isNearZero()) {
            // 近零 → 当清除处理（指南 §3.5）。双删保证不残留。
            ColoringPrismStorage.get().delete(dye.characterId(), dye.inventoryItemId());
            ColoringPrismStorage.get().deleteByCharacterAndItem(player.getId(), itemId);
            log.info("[ColoringPrism] CLEAR via near-zero CONFIRM char={} itemId={}", player.getId(), itemId);
        } else {
            ColoringPrismStorage.get().upsert(dye);
            log.info("[ColoringPrism] CONFIRM char={} itemId={} h={} s={} l={} invPk={}",
                    player.getId(), itemId, h, s, l, dye.inventoryItemId());
        }

        // 本人完整列表；他人只收该角色的 singleton（指南 §3.5）。
        player.sendPacket(ColoringPrismPackets.dyeList(player.getId()));
        List<ColoringPrismDye> singleton = List.of(dye);
        player.getMap().broadcastMessage(player,
                ColoringPrismPackets.dyeMerge(player.getId(), singleton), false);
    }

    /** CLEAR：归属校验 → 双删（invPk + (charId,itemId)）→ 本人全量 + 他人全量。 */
    private void clear(Character player, byte invType, short slot, int itemId) {
        final Item item = resolveOwnedItem(player, invType, slot, itemId);
        if (item == null) {
            log.warn("[ColoringPrism] CLEAR rejected: item not found/owned char={} invType={} slot={} itemId={}",
                    player.getId(), invType, slot, itemId);
            return;
        }
        final long invPk = resolveInventoryItemId(player.getId(), invType, slot, itemId);
        ColoringPrismStorage.get().delete(player.getId(), invPk);
        ColoringPrismStorage.get().deleteByCharacterAndItem(player.getId(), itemId);
        log.info("[ColoringPrism] CLEAR char={} itemId={} invPk={}", player.getId(), itemId, invPk);

        player.sendPacket(ColoringPrismPackets.dyeList(player.getId()));
        player.getMap().broadcastMessage(player,
                ColoringPrismPackets.dyeMerge(player.getId()), false);
    }

    /**
     * 取回玩家确实持有的装备。已穿戴（slot<0/invType==-1）从 EQUIPPED 按 slot 取，
     * 否则按 invType 对应的背包取；itemId 必须一致。现金属性由客户端+ItemData 侧校验，
     * 服务端这里再做一次 isCash 交叉校验（防止伪造普通装备走染色）。
     */
    private Item resolveOwnedItem(Character player, byte invType, short slot, int itemId) {
        final InventoryType type;
        if (slot < 0 || invType == -1) {
            type = InventoryType.EQUIPPED;
        } else {
            type = InventoryType.getByType(invType);
        }
        // getByType 对未知值返回 UNDEFINED；Equip 类品类才可能染色。
        if (type != InventoryType.EQUIPPED && type != InventoryType.EQUIP) return null;

        Inventory inv = player.getInventory(type);
        inv.lockInventory();
        Item item;
        try {
            item = inv.getItem(slot);
        } finally {
            inv.unlockInventory();
        }
        if (item == null || item.getItemId() != itemId) return null;
        // 现金装备判定（指南 §1：必须现金装备）。ItemInformationProvider.isCash 以数据为准。
        if (!org.gms.server.ItemInformationProvider.getInstance().isCash(itemId)) return null;
        // 已穿戴槽要求真正穿戴（Equip 实例），背包槽允许 EQUIP 内的 Equip。
        if (!(item instanceof Equip)) return null;
        return item;
    }

    /** 按 (角色, 槽位, itemId) 查 inventoryitems 主键；查不到时回退为稳定的组合键。 */
    private long resolveInventoryItemId(int charId, byte invType, short slot, int itemId) {
        final int wireType = (slot < 0 || invType == -1)
                ? InventoryType.EQUIPPED.getType() : InventoryType.EQUIP.getType();
        try (Connection con = DatabaseConnection.getConnection();
             PreparedStatement ps = con.prepareStatement(
                     "SELECT inventoryitemid FROM inventoryitems "
                             + "WHERE characterid = ? AND inventorytype = ? AND position = ? AND itemid = ? "
                             + "LIMIT 1")) {
            ps.setInt(1, charId);
            ps.setInt(2, wireType);
            ps.setInt(3, slot);
            ps.setInt(4, itemId);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) return rs.getLong("inventoryitemid");
            }
        } catch (SQLException e) {
            log.warn("[ColoringPrism] resolveInventoryItemId SQL failed char={} itemId={}: {}",
                    charId, itemId, e.getMessage());
        }
        // 兜底：DB 未就绪（表/列缺失）时用一个稳定合成主键，至少保证本次会话内 upsert/delete 自洽。
        // 注意：这只在库存行查不到时出现；正常路径不会走到。
        return (((long) charId << 32) & 0xFFFFFFFFL) | (itemId & 0xFFFFFFFFL);
    }

    /** 品类校验：104 上衣 / 105 套服 / 106 裤 / 110 披风 / 170 现金武器（指南 §3.5）。 */
    private static boolean isDyeable(int itemId) {
        int cat = itemId / 10000;
        return cat == 104 || cat == 105 || cat == 106 || cat == 110 || cat == 170;
    }

    private static float bits(int raw) {
        return Float.intBitsToFloat(raw);
    }

    private static float clamp(float v, float lo, float hi) {
        return v < lo ? lo : (v > hi ? hi : v);
    }

    @Override
    public boolean validateState(Client c) {
        return true;  // 与 WeaponTintHandler 一致，不限制登录态/地图态
    }
}
