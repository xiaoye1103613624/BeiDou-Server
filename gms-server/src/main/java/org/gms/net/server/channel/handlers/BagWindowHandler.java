package org.gms.net.server.channel.handlers;

import org.gms.client.Client;
import org.gms.client.Character;
import org.gms.client.inventory.Inventory;
import org.gms.client.inventory.InventoryType;
import org.gms.client.inventory.Item;
import org.gms.client.inventory.manipulator.InventoryManipulator;
import org.gms.net.AbstractPacketHandler;
import org.gms.net.packet.InPacket;
import org.gms.server.StorageBag;
import org.gms.util.PacketCreator;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * 收纳背包 C→S handler（BAG_WINDOW 0x3724）— 2026-11-30.
 *
 * 5 分类对应 InventoryType EQUIP/USE/SETUP/ETC/CASH，独立额外储物空间，per-character。
 * 服务端权威：每次操作后回整包快照。道具存 inventoryitems(type 10..14)/inventoryequipment，
 * 复用 ItemFactory 序列化，不动 Character.load/save 主链。
 *
 * 请求 wire: byte action(0 OPEN/1 WITHDRAW/2 DEPOSIT/3 MERGE/4 MOVE)
 *          + byte bagKind(0..4)
 *          + [WITHDRAW: short bagSlot] [DEPOSIT: short invSlot]
 *            [MOVE: short from, short to]
 */
public final class BagWindowHandler extends AbstractPacketHandler {
    private static final Logger log = LoggerFactory.getLogger(BagWindowHandler.class);

    @Override
    public final void handlePacket(InPacket p, Client c) {
        if (p.available() < 2) {
            c.sendPacket(PacketCreator.enableActions());
            return;
        }
        final byte action = p.readByte();
        final byte bagKind = p.readByte();
        final Character chr = c.getPlayer();
        if (chr == null || bagKind < 0 || bagKind >= StorageBag.KINDS) {
            c.sendPacket(PacketCreator.enableActions());
            return;
        }
        final int charId = chr.getId();
        final InventoryType invType = StorageBag.kindToInventoryType(bagKind);
        final int slotLimit = invType == InventoryType.CASH ? 96 : chr.getInventory(invType).getSlotLimit();

        StorageBag bag;
        try {
            bag = StorageBag.load(charId, bagKind);
        } catch (RuntimeException e) {
            log.error("[StorageBag] load failed char={} kind={}", charId, bagKind, e);
            c.sendPacket(PacketCreator.enableActions());
            return;
        }

        boolean changed = false;
        switch (action) {
            case 0: // OPEN —— 只回快照
                break;
            case 1: { // WITHDRAW：bagSlot → 背包
                if (p.available() < 2) break;
                short bagSlot = p.readShort();
                Item item = bag.takeOut(bagSlot);
                if (item != null && InventoryManipulator.addFromDrop(c, item)) {
                    changed = true;
                } else if (item != null) {
                    // 背包满：放回原袋，避免丢道具。
                    bag.store(item, slotLimit);
                }
                break;
            }
            case 2: { // DEPOSIT：背包 invSlot → bag（按大类型校验）
                if (p.available() < 2) break;
                short invSlot = p.readShort();
                Inventory inv = chr.getInventory(invType);
                Item item = inv.getItem(invSlot);
                if (item == null || !StorageBag.accepts(bagKind, item.getItemId())) {
                    chr.dropMessage(1, "该道具不能放入此分类。");
                    break;
                }
                // 从背包移除并加入袋（先校验容量）。
                if (bag.getItems().size() >= slotLimit) {
                    chr.dropMessage(1, "收纳空间已满。");
                    break;
                }
                InventoryManipulator.removeFromSlot(c, invType, invSlot, item.getQuantity(), true, false);
                if (bag.store(item, slotLimit)) {
                    changed = true;
                } else {
                    InventoryManipulator.addFromDrop(c, item); // 回滚
                }
                break;
            }
            case 3: // MERGE：同类堆叠合并
                bag.merge();
                changed = true;
                break;
            case 4: { // MOVE：调整袋内顺序 from → to
                if (p.available() < 4) break;
                short from = p.readShort();
                short to = p.readShort();
                bag.move(from, to);
                changed = true;
                break;
            }
            default:
                c.sendPacket(PacketCreator.enableActions());
                return;
        }

        if (changed) {
            bag.save();
        }
        c.sendPacket(PacketCreator.bagWindowSnapshot(bagKind, slotLimit, bag.getItems()));
        log.info("[StorageBag] action={} kind={} char={} items={}", action, bagKind, charId, bag.getItems().size());
    }
}
