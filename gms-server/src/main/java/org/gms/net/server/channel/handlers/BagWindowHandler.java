package org.gms.net.server.channel.handlers;

import org.gms.client.Client;
import org.gms.client.Character;
import org.gms.client.inventory.Inventory;
import org.gms.client.inventory.InventoryType;
import org.gms.client.inventory.Item;
import org.gms.client.inventory.manipulator.InventoryManipulator;
import org.gms.config.GameConfig;
import org.gms.net.AbstractPacketHandler;
import org.gms.net.packet.InPacket;
import org.gms.server.CashShop;
import org.gms.server.StorageBag;
import org.gms.util.PacketCreator;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.concurrent.locks.Lock;

/**
 * 收纳背包 C→S handler（BAG_WINDOW 0x3724）— 2026-11-30 实现 + 2026-12-01 全功能扩展。
 *
 * 5 分类对应 InventoryType EQUIP/USE/SETUP/ETC/CASH，独立额外储物空间，per-character。
 * 服务端权威：每次操作后回整包快照。道具存 inventoryitems(type 10..14)/inventoryequipment，
 * 复用 ItemFactory 序列化，不动 Character.load/save 主链。
 *
 * === 2026-12-01 P0 并发修复 ===
 * 所有操作整体包在 StorageBag.lockFor(charId, kind) 共享锁内，load→mod→save 串行原子，
 * 杜绝旧实现「每请求 new 实例 + 私有锁」导致的并发整包覆盖丢道具。
 *
 * === 2026-12-01 新增 action ===
 * 5 AUTO：按当前标签的 InventoryType 把角色背包正槽道具逐件移入扩展背包（一次原子操作）。
 * 6 SORT：按 itemId 排序当前标签格子内道具（move 语义）。
 * 7 EXPAND：确认后扣 1000 点券，当前标签 slotLimit +5，硬顶拒绝，DB 持久化，失败原子回滚。
 *
 * 请求 wire: byte action(0 OPEN/1 WITHDRAW/2 DEPOSIT/3 MERGE/4 MOVE/5 AUTO/6 SORT/7 EXPAND)
 *          + byte bagKind(0..4)
 *          + [WITHDRAW: short bagSlot] [DEPOSIT: short invSlot] [MOVE: short from, short to]
 */
public final class BagWindowHandler extends AbstractPacketHandler {
    private static final Logger log = LoggerFactory.getLogger(BagWindowHandler.class);

    /** 2026-12-01 扩槽：1000 点券 → +5 格（独立上限，每标签）。 */
    private static final int EXPAND_COST = 1000;
    private static final int EXPAND_DELTA = 5;

    /**
     * 2026-12-01 用途收集的扫描容器（全背包，不再只扫 kindToInventoryType 单一容器）。
     * 用户拍板按"用途"收集，而用途与 InventoryType 不一一对应：
     *   坐骑本体(190xxxx)是 EQUIP 装备、坐骑道具(226xxxx)是 CASH/USE，
     *   椅子(301xxxx)是 SETUP，现金道具散布 CASH/EQUIP——只扫一个容器会漏。
     * 故 AUTO/DEPOSIT 遍历这 5 个正槽容器，按 StorageBag.accepts(kind,itemId) 用途判定过滤，
     * 移除时用 item.getInventoryType() 精确回到其真实容器（不是 kindToInventoryType）。
     * 不含 EQUIPPED（负槽已穿戴装备，用户明确"装备不进扩展背包"）。
     */
    private static final InventoryType[] SCAN_TYPES = {
        InventoryType.EQUIP, InventoryType.USE, InventoryType.SETUP,
        InventoryType.ETC, InventoryType.CASH
    };

    /** 道具在角色背包中的 (容器类型, 正槽位)，供用途扫描后精确移除。 */
    private static final class InvSlot {
        final InventoryType type;
        final short slot;
        InvSlot(InventoryType type, short slot) { this.type = type; this.slot = slot; }
    }

    /** 复制道具并改数量（仅可堆叠道具调用；装备走整件分支）。 */
    private static Item copyWithQuantity(Item src, int qty) {
        Item copy = src.copy();
        copy.setQuantity((short) qty);
        return copy;
    }

    /**
     * 2026-12-01 互拖指定数量：从扩展背包 slot 拆出 qty 份。
     * 返回可转移给角色背包的 Item；袋内原件数量减少（qty>=原件数量则整件取出，含 Equip）。
     * 调用方须已持有共享锁。null = slot 无效或 qty<=0。
     */
    private static Item splitFromBag(StorageBag bag, int slot, int qty, boolean[] wholeOut) {
        Item src = bag.getItem(slot);
        if (src == null) {
            return null;
        }
        // 2026-12-04 P0 真机根因修复：客户端所有取出路径 qty 均为 0/-1
        // （双击/右键/丢地图默认0，拖到背包 icon count 因上轮"隐藏0"为-1），
        // 而注释 :81 契约明确 qty<=0 = 整栈。旧实现 qty<=0 return null 导致
        // 取出 100% 静默失败。按契约归一化：qty<=0 视为整栈（total）。
        short total = src.getQuantity();
        if (qty <= 0) {
            qty = total;
        }
        if (total <= 1 || qty >= total) {
            wholeOut[0] = true;
            return bag.takeOut(slot); // 整件（装备/单件/数量不足一次拆走）
        }
        wholeOut[0] = false;
        Item part = src.copy();
        part.setQuantity((short) qty);
        src.setQuantity((short) (total - qty));
        return part;
    }

    /**
     * 扫描角色背包全部正槽，挑出符合 kind 用途的道具位置。
     * 只收 position>0 的普通背包格（排除 EQUIPPED 负槽），避免动到已穿戴装备。
     */
    private static java.util.List<InvSlot> scanCandidates(Character chr, int kind) {
        java.util.List<InvSlot> out = new ArrayList<>();
        for (InventoryType type : SCAN_TYPES) {
            Inventory inv = chr.getInventory(type);
            if (inv == null) continue;
            for (Item it : inv.list()) {
                if (it == null || it.getPosition() <= 0) continue;
                if (StorageBag.accepts(kind, it.getItemId())) {
                    out.add(new InvSlot(type, it.getPosition()));
                }
            }
        }
        return out;
    }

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

        // === P0 修复：整个 load→mod→save 在同一个共享锁内完成 ===
        final Lock lock = StorageBag.lockFor(charId, bagKind);
        lock.lock();
        try {
            StorageBag bag;
            try {
                bag = StorageBag.load(charId, bagKind);
            } catch (RuntimeException e) {
                log.error("[StorageBag] load failed char={} kind={}", charId, bagKind, e);
                c.sendPacket(PacketCreator.enableActions());
                return;
            }
            // 独立上限：从 bag 实例读（DAO 已加载），不再继承主背包 slotLimit。
            final int slotLimit = bag.getSlotLimit();

            boolean changed = false;
            switch (action) {
                case 0: // OPEN —— 只回快照（行为保持）
                    break;
                case 1: { // WITHDRAW：bagSlot → 背包（2026-12-01 支持指定数量；旧包 available()<4 整栈）
                    if (p.available() < 2) break;
                    short bagSlot = p.readShort();
                    int qty = 0;
                    if (p.available() >= 2) {
                        qty = p.readShort(); // 0 = 整栈（双击/旧客户端）
                    }
                    final boolean[] wholeOut = { false };
                    Item item = splitFromBag(bag, bagSlot, qty, wholeOut);
                    if (item != null && InventoryManipulator.addFromDrop(c, item)) {
                        changed = true;
                        // 2026-12-04：整件取出（默认穿戴路径）记录来源，供 unequip 自动归还原槽。
                        // 部分拆栈（wholeOut=false，原件仍在袋）不记——那件物品本来就在袋里。
                        if (wholeOut[0]) StorageBag.recordUnequipReturn(item, charId, bagKind, bagSlot);
                        log.info("[StorageBag] WITHDRAW char={} kind={} slot={} qty={}",
                                charId, bagKind, bagSlot, qty);
                    } else if (item != null) {
                        // 背包满：回滚。2026-12-01 拆栈修正：
                        //   · 整件取出（splitFromBag 用了 takeOut）→ 原件已不在袋，restore 回原槽；
                        //   · 部分拆出（原件仍留袋且已减量）→ 把 qty 加回原件，不能 restore
                        //     （否则袋里同时出现"减量原件 + 拆出部分"两份，凭空复制道具）。
                        if (!wholeOut[0]) {
                            // 部分拆出：原件仍在 bagSlot（且已减量），把 qty 加回它。
                            Item remaining = bag.getItem(bagSlot);
                            if (remaining != null && remaining.getItemId() == item.getItemId()) {
                                remaining.setQuantity((short) Math.min(Short.MAX_VALUE,
                                        remaining.getQuantity() + item.getQuantity()));
                                log.info("[StorageBag] WITHDRAW partial rolled back char={} kind={} slot={} qty={}",
                                        charId, bagKind, bagSlot, item.getQuantity());
                            } else {
                                log.error("[StorageBag] WITHDRAW partial rollback ANOMALY char={} kind={} slot={}",
                                        charId, bagKind, bagSlot);
                            }
                        } else if (!bag.restore(bagSlot, item)) {
                            // 整件取出：原件已不在袋，restore 回原槽。
                            log.error("[StorageBag] WITHDRAW rollback failed char={} kind={} slot={} item={}",
                                    charId, bagKind, bagSlot, item.getItemId());
                        }
                    }
                    break;
                }
                case 2: { // DEPOSIT：背包 invSlot → bag（2026-12-01 用途校验 + 全背包定位）
                    if (p.available() < 2) break;
                    short invSlot = p.readShort();
                    // 先按 kindToInventoryType 的源容器取（老客户端拖入路径，零回归）；
                    // 取不到再全背包按正槽号找（坐骑本体在 EQUIP、现金道具在 CASH 等跨容器场景）。
                    Item item = null;
                    InventoryType sourceType = invType;
                    Inventory primary = chr.getInventory(sourceType);
                    if (primary != null) {
                        item = primary.getItem(invSlot);
                    }
                    if (item == null) {
                        for (InventoryType t : SCAN_TYPES) {
                            if (t == sourceType) continue;
                            Inventory inv = chr.getInventory(t);
                            Item found = inv != null ? inv.getItem(invSlot) : null;
                            if (found != null && found.getPosition() > 0) {
                                item = found;
                                sourceType = t;
                                break;
                            }
                        }
                    }
                    if (item == null || !StorageBag.accepts(bagKind, item.getItemId())) {
                        chr.dropMessage(1, "该道具不能放入此分类。");
                        break;
                    }
                    // 2026-12-01 互拖指定数量：追加的 short qty（0=整栈，旧包无此字段）。
                    int qty = 0;
                    if (p.available() >= 2) {
                        qty = p.readShort();
                    }
                    // 2026-12-04：拖到指定空槽——第4个 short targetBagSlot（-1=未指定/顺延，旧包无此字段）。
                    // 客户端 BagPackets.deposit 已追加该字段，读到后按槽存，避免 firstFreeSlot 顺延。
                    short targetBagSlot = -1;
                    if (p.available() >= 2) {
                        targetBagSlot = p.readShort();
                    }
                    // 从背包移除并加入袋（先校验容量，双校验保持）。
                    if (bag.getItems().size() >= slotLimit) {
                        chr.dropMessage(1, "收纳空间已满。");
                        break;
                    }
                    int amount = (qty <= 0) ? item.getQuantity() : Math.min(qty, item.getQuantity());
                    if (amount <= 0) {
                        break;
                    }
                    // 2026-12-05 P0：始终复制再转移。旧版整件分支 toStore=item 原件引用，
                    // removeFromSlot(:252) 把该对象数量减到0后，storeAt 的 quantity<=0 归一化
                    // 把它改成1 → N件变1件（"移入数量不符"真凶）。copy 在 removeFromSlot 前
                    // 拿到的是原始数量，避免与背包中被减量的对象共享引用。
                    Item toStore = copyWithQuantity(item, amount);
                    InventoryManipulator.removeFromSlot(c, sourceType, invSlot, (short) amount, true, false);
                    // 2026-12-04：拖到空槽直接落该槽（targetBagSlot>=0），否则末尾追加（旧语义）。
                    boolean stored = (targetBagSlot >= 0)
                            ? bag.storeAt(toStore, targetBagSlot)
                            : bag.store(toStore);
                    if (stored) {
                        changed = true;
                        log.info("[StorageBag] DEPOSIT char={} kind={} slot={} qty={} target={}",
                                charId, bagKind, invSlot, amount, targetBagSlot);
                    } else {
                        InventoryManipulator.addFromDrop(c, toStore); // 回滚
                    }
                    break;
                }
                case 3: // MERGE：同类堆叠合并（行为保持）
                    bag.merge();
                    changed = true;
                    break;
                case 4: { // MOVE：调整袋内顺序 from → to（行为保持）
                    if (p.available() < 4) break;
                    short from = p.readShort();
                    short to = p.readShort();
                    bag.move(from, to);
                    changed = true;
                    break;
                }
                case 5: { // 2026-12-01 AUTO：全背包按"用途"扫描正槽，逐件移入（一次原子操作）
                    // 用途分类根因修复：旧实现只扫 chr.getInventory(invType) 单个 InventoryType 容器
                    // 且 accepts 按大类型 → "装备"标签把全部装备收进去。
                    // 新实现用 scanCandidates 遍历 EQUIP/USE/SETUP/ETC/CASH 全部正槽，
                    // accepts 按用途判定（卷轴/矿石/坐骑/椅子/现金），移除时用候选自带的真实容器类型。
                    List<InvSlot> candidates = scanCandidates(chr, bagKind);
                    int moved = 0;
                    for (InvSlot cand : candidates) {
                        if (bag.getItems().size() >= slotLimit) {
                            break; // 袋子满，停止
                        }
                        Inventory inv = chr.getInventory(cand.type);
                        Item it = inv != null ? inv.getItem(cand.slot) : null;
                        // 前一件移除可能导致后续槽位漂移，重取并按用途二次校验。
                        if (it == null || it.getPosition() <= 0
                                || !StorageBag.accepts(bagKind, it.getItemId())) {
                            continue;
                        }
                        InventoryManipulator.removeFromSlot(c, cand.type, cand.slot, it.getQuantity(), true, false);
                        if (bag.store(it)) {
                            ++moved;
                        } else {
                            InventoryManipulator.addFromDrop(c, it); // 单件失败回滚，继续下一件
                        }
                    }
                    if (moved > 0) {
                        changed = true;
                    }
                    chr.dropMessage(1, "自动收集完成，共移入 " + moved + " 件。");
                    log.info("[StorageBag] AUTO char={} kind={} moved={} limit={}", charId, bagKind, moved, slotLimit);
                    break;
                }
                case 6: // 2026-12-01 SORT：按 itemId 排序当前标签格子内道具（move 语义）
                    if (bag.sort()) {
                        changed = true;
                        log.info("[StorageBag] SORT char={} kind={} items={}", charId, bagKind, bag.getItems().size());
                    }
                    break;
                case 7: { // 2026-12-01 EXPAND：扣 1000 点券 +5 格 + DB 持久化，失败原子回滚
                    final CashShop cs = chr.getCashShop();
                    // 硬顶：与 Character.canGainSlots 同口径（配置 inventory_slot_limit，缺省 96）。
                    short configured = GameConfig.getServerShort("inventory_slot_limit");
                    final int hardCap = configured > 0 ? configured : 96;
                    if (slotLimit + EXPAND_DELTA > hardCap) {
                        chr.dropMessage(1, "收纳空间已达上限。");
                        log.warn("[StorageBag] EXPAND capped char={} kind={} limit={} cap={}",
                                charId, bagKind, slotLimit, hardCap);
                        break;
                    }
                    if (cs.getCash(CashShop.NX_CREDIT) < EXPAND_COST) {
                        chr.dropMessage(1, "点券不足。");
                        break;
                    }
                    // 先扣点券，再扩上限+DB 持久化；持久化失败则回滚点券（同一锁内，原子）。
                    cs.gainCash(CashShop.NX_CREDIT, -EXPAND_COST);
                    if (!bag.expand(EXPAND_DELTA, slotLimit + EXPAND_DELTA)) {
                        cs.gainCash(CashShop.NX_CREDIT, EXPAND_COST); // 回滚点券
                        chr.dropMessage(1, "扩展失败，请稍后重试。");
                        log.warn("[StorageBag] EXPAND persist failed, rolled back NX char={} kind={}",
                                charId, bagKind);
                        break;
                    }
                    // 点券与上限都随 chr.saveCharToDB() 一并落库（Character.java:8691 cashShop.save）。
                    chr.saveCharToDB();
                    changed = true; // 下发新 slotLimit 快照
                    chr.dropMessage(1, "扩展成功，当前 " + bag.getSlotLimit() + " 格。");
                    log.info("[StorageBag] EXPAND ok char={} kind={} cost={} limit={}",
                            charId, bagKind, EXPAND_COST, bag.getSlotLimit());
                    break;
                }
                default:
                    c.sendPacket(PacketCreator.enableActions());
                    return;
            }

            if (changed) {
                bag.save();
            }
            // 快照末尾追加 atLimit 标志（旧客户端只读到 items，忽略多余字节 → 零回归）。
            c.sendPacket(PacketCreator.bagWindowSnapshot(bagKind, bag.getSlotLimit(),
                    bag.getItems(), bag.isAtLimit()));
            log.info("[StorageBag] action={} kind={} char={} items={} limit={}",
                    action, bagKind, charId, bag.getItems().size(), bag.getSlotLimit());
        } finally {
            lock.unlock();
        }
    }
}
