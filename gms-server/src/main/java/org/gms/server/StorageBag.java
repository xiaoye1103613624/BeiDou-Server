package org.gms.server;

import org.gms.client.inventory.InventoryType;
import org.gms.client.inventory.Item;
import org.gms.client.inventory.ItemFactory;
import org.gms.constants.inventory.ItemConstants;
import org.gms.util.Pair;
import org.gms.util.DatabaseConnection;

import java.sql.*;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.locks.Lock;
import java.util.concurrent.locks.ReentrantLock;

/**
 * Storage Bag (收纳背包) — 2026-11-30 低风险实现.
 *
 * 5 个分类 = 装备/消耗/设置/其他/特殊，对应 InventoryType EQUIP/USE/SETUP/ETC/CASH，
 * 独立额外储物空间（与主背包/仓库隔离），per-character。
 *
 * 设计原则：不动 Character.load/save 主链。道具完全复用 ItemFactory 的
 * loadItems/saveItems 序列化（存 inventoryitems + inventoryequipment，装备属性不丢），
 * 每个分类用独立 ItemFactory type（10..14）区分，storage key = characterid。
 * 槽位上限与主背包 slotmax 同源（由 handler 从 Character 传入并下发）。
 */
public final class StorageBag {
    public static final int KINDS = 5;

    /** 分类 kind → ItemFactory（type 10..14，account=false → keyed by characterid）。 */
    private static final ItemFactory[] FACTORY = {
        ItemFactory.BAG_EQUIP,   // 0 装备
        ItemFactory.BAG_USE,     // 1 消耗
        ItemFactory.BAG_SETUP,   // 2 设置
        ItemFactory.BAG_ETC,     // 3 其他
        ItemFactory.BAG_CASH     // 4 特殊(cash)
    };

    private final int characterId;
    private final int kind;
    private final ItemFactory factory;
    private final List<Item> items = new ArrayList<>();
    private final Lock lock = new ReentrantLock(true);

    private StorageBag(int characterId, int kind) {
        this.characterId = characterId;
        this.kind = kind;
        this.factory = FACTORY[kind];
    }

    public static StorageBag load(int characterId, int kind) {
        if (kind < 0 || kind >= KINDS) {
            throw new IllegalArgumentException("bag kind out of range: " + kind);
        }
        StorageBag bag = new StorageBag(characterId, kind);
        try (Connection con = DatabaseConnection.getConnection()) {
            // 复用 ItemFactory：type=FACTORY.value，id=characterid（account=false）。
            for (Pair<Item, InventoryType> p : bag.factory.loadItems(characterId, false)) {
                bag.items.add(p.getLeft());
            }
        } catch (SQLException e) {
            throw new RuntimeException("StorageBag load failed kind=" + kind, e);
        }
        return bag;
    }

    public void save() {
        lock.lock();
        try (Connection con = DatabaseConnection.getConnection()) {
            List<Pair<Item, InventoryType>> rows = new ArrayList<>();
            for (Item item : items) {
                rows.add(new Pair<>(item, item.getInventoryType()));
            }
            factory.saveItems(rows, characterId, con);
        } catch (SQLException e) {
            throw new RuntimeException("StorageBag save failed kind=" + kind, e);
        } finally {
            lock.unlock();
        }
    }

    public int getKind() { return kind; }
    public List<Item> getItems() { return items; }
    public Lock getLock() { return lock; }

    /** 取指定 slot 的道具（slot = 客户端网格序号，顺序即 list 下标）。 */
    public Item getItem(int slot) {
        lock.lock();
        try {
            return (slot >= 0 && slot < items.size()) ? items.get(slot) : null;
        } finally {
            lock.unlock();
        }
    }

    /** 存入道具并分配末尾 slot；isFull 由 handler 按 slotLimit 判断。 */
    public boolean store(Item item, int slotLimit) {
        lock.lock();
        try {
            if (items.size() >= slotLimit) {
                return false;
            }
            item.setPosition((short) items.size());
            items.add(item);
            return true;
        } finally {
            lock.unlock();
        }
    }

    /** 取出道具（按 slot）；hydration 后由 handler 调 save 落库。 */
    public Item takeOut(int slot) {
        lock.lock();
        try {
            if (slot < 0 || slot >= items.size()) {
                return null;
            }
            Item removed = items.remove(slot);
            // 重排后续 slot，保持 list 下标 == position 连续。
            for (int i = slot; i < items.size(); ++i) {
                items.get(i).setPosition((short) i);
            }
            return removed;
        } finally {
            lock.unlock();
        }
    }

    /** 袋内换位（MOVE）：把 from 位道具移动到 to 位。 */
    public void move(int from, int to) {
        lock.lock();
        try {
            if (from < 0 || from >= items.size() || to < 0 || to >= items.size() || from == to) {
                return;
            }
            Item moved = items.remove(from);
            items.add(to, moved);
            for (int i = 0; i < items.size(); ++i) {
                items.get(i).setPosition((short) i);
            }
        } finally {
            lock.unlock();
        }
    }

    /** 同类堆叠合并（MERGE）：把重复 itemId 的数量累加到首个，移除其余。 */
    public void merge() {
        lock.lock();
        try {
            java.util.Map<Integer, Item> first = new java.util.HashMap<>();
            java.util.List<Item> toRemove = new java.util.ArrayList<>();
            for (Item item : items) {
                Item prev = first.get(item.getItemId());
                if (prev != null && item.getQuantity() > 0) {
                    // 只在可堆叠（非装备）时合并。
                    if (!(item instanceof org.gms.client.inventory.Equip)) {
                        prev.setQuantity((short) Math.min(Short.MAX_VALUE, prev.getQuantity() + item.getQuantity()));
                        toRemove.add(item);
                        continue;
                    }
                }
                first.put(item.getItemId(), item);
            }
            for (Item item : toRemove) {
                items.remove(item);
            }
            for (int i = 0; i < items.size(); ++i) {
                items.get(i).setPosition((short) i);
            }
        } finally {
            lock.unlock();
        }
    }

    /** 该分类是否接受此道具（按道具大类型校验）。 */
    public static boolean accepts(int kind, int itemId) {
        if (kind < 0 || kind >= KINDS) {
            return false;
        }
        InventoryType type = ItemConstants.getInventoryType(itemId);
        return type == kindToInventoryType(kind);
    }

    /** kind → InventoryType（0 EQUIP,1 USE,2 SETUP,3 ETC,4 CASH）。 */
    public static InventoryType kindToInventoryType(int kind) {
        switch (kind) {
            case 0: return InventoryType.EQUIP;
            case 1: return InventoryType.USE;
            case 2: return InventoryType.SETUP;
            case 3: return InventoryType.ETC;
            case 4: return InventoryType.CASH;
            default: return null;
        }
    }
}
