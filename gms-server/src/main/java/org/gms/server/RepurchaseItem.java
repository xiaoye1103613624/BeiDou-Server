/*
	This file is part of the OdinMS Maple Story Server
    Copyright (C) 2008 Patrick Huy <patrick.huy@frz.cc>
	       Matthias Butz <matze@odinms.de>
	       Jan Christian Meyer <vimes@odinms.de>

    This program is free software: you can redistribute it and/or modify
    it under the terms of the GNU Affero General Public License as
    published by the Free Software Foundation version 3 as published by
    the Free Software Foundation. You may not use, modify or distribute
    this program under any other version of the GNU Affero General Public
    License.

    This program is distributed in the hope that it will be useful,
    but WITHOUT ANY WARRANTY; without even the implied warranty of
    MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
    GNU Affero General Public License for more details.

    You should have received a copy of the GNU Affero General Public License
    along with this program.  If not, see <http://www.gnu.org/licenses/>.
*/
package org.gms.server;

import org.gms.client.inventory.Item;

/**
 * NPC 商店回购列表条目（原生 repurchase，2026-12-01）。
 *
 * <p>依据：
 * <ul>
 *   <li>197 MapleShop.java:270/273 —— 卖出时 {@code new MapleShopItem(item.copy())}，
 *       即回购项必须保存实际丢失 Item 的一份副本，而非只记 itemId；</li>
 *   <li>282 Char.java:292 —— per-character 的 repurchaseItems 列表，上限 10、session-only；</li>
 *   <li>NATIVE-REPURCHASE-PLAN.md「锁定的 wire 规范」——包尾每条写
 *       (int itemId, short qty, int price, int position)，回购买回时按 position 索引。</li>
 * </ul>
 *
 * <p>保留原 {@link Item} 对象的原因：玩家卖给 NPC 的可能是带卷轴/旗标/宠物 ID/可达期
 * 的具体实例，回购必须把「同一个」物品还回去（潜在能力不丢），而不是重新 addById
 * 生成一个全新实例。价格固定为卖出时结算的收宝数（回购按记录 price 扣款，与 197 一致）。
 */
public class RepurchaseItem {
    /** 道具 ID（wire: int itemId） */
    private final int itemId;
    /** 卖出/可回购数量（wire: short qty），卖出时实际丢失的数量 */
    private final short qty;
    /** 卖出时结算给玩家的枫币数，回购按此价扣回（wire: int price） */
    private final int price;
    /**
     * 实际丢失 Item 的副本（197 MapleShop.java:270/273 item.copy()）。
     * 回购成功时以此对象原样还给玩家，保留卷轴/旗标/宠物 ID 等实例属性。
     */
    private final Item item;

    public RepurchaseItem(int itemId, short qty, int price, Item item) {
        this.itemId = itemId;
        this.qty = qty;
        this.price = price;
        this.item = item;
    }

    public int getItemId() {
        return itemId;
    }

    public short getQty() {
        return qty;
    }

    public int getPrice() {
        return price;
    }

    public Item getItem() {
        return item;
    }
}
