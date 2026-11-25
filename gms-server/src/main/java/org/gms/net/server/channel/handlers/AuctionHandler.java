package org.gms.net.server.channel.handlers;

import org.gms.client.Character;
import org.gms.client.Client;
import org.gms.client.inventory.InventoryType;
import org.gms.client.inventory.Item;
import org.gms.client.inventory.manipulator.InventoryManipulator;
import org.gms.config.GameConfig;
import org.gms.net.AbstractPacketHandler;
import org.gms.net.opcodes.SendOpcode;
import org.gms.net.packet.InPacket;
import org.gms.net.packet.OutPacket;
import org.gms.net.packet.Packet;
import org.gms.service.AuctionService;
import org.gms.service.AuctionService.AuctionItem;
import org.gms.service.AuctionService.BuyResult;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.List;

/**
 * 拍卖行请求处理器（197 TMS280 → s9 移植，CP 0x3751）。
 *
 * <p>13 种模式（197 MtsOpcode）：
 * <pre>
 *   0  进入拍卖        1  离开拍卖        10 上架道具        11 重新上架
 *   12 下架道具        20 购买道具        21 购买道具_带数量  30 领取报酬
 *   31 领取物品        40 首页搜索        41 行情搜索        50 出售窗口
 *   51 完成窗口
 * </pre>
 * <b>本版实现 6 种核心模式</b>：进入(0) / 上架(10) / 下架(12) / 购买(20) / 搜索(40,41) / 领取(30,31)。
 * 其余 7 种（离开1、重新上架11、购买数量21、出售窗口50、完成窗口51、以及搜索里的行情单独分支）
 * 留明确 TODO —— 见各 case 分支注释；协议骨架先通，UI 由 lead 完成。
 *
 * <p>诚实边界：
 * <ol>
 *   <li>客户端发包格式按 197 的 {@code handleAuction} 逐字段读取（type=int，再按模式读）；
 *       s9 客户端 UI 尚未实现，真实联调前需 lead 确认 0x3751 的载荷顺序，如有偏差只改本类读取部分。</li>
 *   <li>回包使用本移植自身的私有 opcode（AUCTION_*），不复用 197 的 MTS_OPERATION；
 *       条目载荷只写基础字段（invId/status/ meso/过期时间/ itemid/quantity/owner 等），
 *       <b>不含 197 PacketHelper.addItemInfo 的全量装备字节</b> —— 客户端要渲染完整图标/属性
 *       需 lead 在客户端补解析，或后续把 PacketCreator.addItemInfo 暴露为 public。</li>
 *   <li>不实现频道迁移（离开拍卖）、保证金、税率/邮件的完整业务（197 依赖 World/Timer/MTS），
 *       只保留数据层状态机与金币增减的最小闭环。</li>
 * </ol>
 */
public final class AuctionHandler extends AbstractPacketHandler {
    private static final Logger log = LoggerFactory.getLogger(AuctionHandler.class);

    // 模式常量（197 MtsOpcode）
    private static final int MODE_ENTER = 0;
    private static final int MODE_LEAVE = 1;
    private static final int MODE_LIST = 10;
    private static final int MODE_RELIST = 11;
    private static final int MODE_TAKE_DOWN = 12;
    private static final int MODE_BUY = 20;
    private static final int MODE_BUY_COUNT = 21;
    private static final int MODE_CLAIM_REWARD = 30;
    private static final int MODE_CLAIM_ITEM = 31;
    private static final int MODE_SEARCH_HOME = 40;
    private static final int MODE_SEARCH_QUOTES = 41;
    private static final int MODE_SELL_WINDOW = 50;
    private static final int MODE_COMPLETE_WINDOW = 51;

    // 回包错误码（197 MtsOpcode）
    private static final int ERR_ITEM_NOT_EXIST = 102;
    private static final int ERR_NOT_ENOUGH_MESO = 106;
    private static final int ERR_NOT_ENOUGH_SLOT = 103;
    private static final int ERR_INVENTORY_FULL = 116;

    @Override
    public void handlePacket(InPacket p, Client c) {
        final Character chr = c.getPlayer();
        if (chr == null) {
            return;
        }
        if (p.available() < 4) {
            return;
        }
        final int mode = p.readInt();
        log.debug("[拍卖] 收到请求 chr={} cid={} mode={} avail={}",
                chr.getName(), chr.getId(), mode, p.available());
        try {
            switch (mode) {
                case MODE_ENTER -> handleEnter(c, chr);
                case MODE_LIST -> handleList(c, chr, p);
                case MODE_TAKE_DOWN -> handleTakeDown(c, chr, p);
                case MODE_BUY -> handleBuy(c, chr, p);
                case MODE_CLAIM_REWARD -> handleClaimReward(c, chr, p);
                case MODE_CLAIM_ITEM -> handleClaimItem(c, chr, p);
                case MODE_SEARCH_HOME -> handleSearch(c, chr, p, false);
                case MODE_SEARCH_QUOTES -> handleSearch(c, chr, p, true);
                // 以下 5 种模式本版未实现，保留明确 TODO（见类注释）
                case MODE_LEAVE -> todoMode("离开拍卖", mode, c, chr);
                case MODE_RELIST -> todoMode("重新上架", mode, c, chr);
                case MODE_BUY_COUNT -> todoMode("购买数量", mode, c, chr);
                case MODE_SELL_WINDOW -> todoMode("出售窗口", mode, c, chr);
                case MODE_COMPLETE_WINDOW -> todoMode("完成窗口", mode, c, chr);
                default -> {
                    log.warn("[拍卖] 未知模式 chr={} mode={}（197 参考值 0/1/10/11/12/20/21/30/31/40/41/50/51）",
                            chr.getName(), mode);
                    c.sendPacket(message(mode, ERR_ITEM_NOT_EXIST, 0));
                }
            }
        } catch (Exception e) {
            log.warn("[拍卖] 处理模式 {} 异常 chr={}: {}", mode, chr.getName(), e.toString());
            c.sendPacket(message(mode, ERR_ITEM_NOT_EXIST, 0));
        }
    }

    // ------------------------------------------------------------------------
    // 已实现的核心模式
    // ------------------------------------------------------------------------

    /** 模式 0：进入拍卖 —— 下发在售列表 + 行情列表（197 AuctionHandler:46-51）。 */
    private void handleEnter(Client c, Character chr) {
        c.sendPacket(message(MODE_ENTER, 0, 0));
        c.sendPacket(listPacket(AuctionService.loadQuotes(), MODE_SEARCH_QUOTES));
        c.sendPacket(listPacket(AuctionService.loadSelling(), MODE_SEARCH_HOME));
    }

    /**
     * 模式 10：上架道具（197 AuctionHandler:76-118）。
     * 读包顺序与 197 对齐：int bargain / int itemId / int quantity / long meso /
     * int time / byte inv / short slot / short unk / int cash。
     */
    private void handleList(Client c, Character chr, InPacket p) {
        if (p.available() < 4 + 4 + 4 + 8 + 4 + 1 + 2 + 2 + 4) {
            return;
        }
        boolean bargain = p.readInt() > 0;
        int itemId = p.readInt();
        int quantity = p.readInt();
        long meso = p.readLong();
        int hours = p.readInt();
        byte inv = p.readByte();
        short slot = p.readShort();
        p.readShort(); // 197 保留字段
        p.readInt();   // 197 cash

        InventoryType invType = InventoryType.getByType(inv);
        if (invType == null) {
            chr.dropMessage(1, "拍卖上架失败：背包类型无效。");
            return;
        }
        Item item = chr.getInventory(invType).getItem(slot);
        if (item == null || item.getItemId() != itemId || item.getQuantity() < quantity || quantity <= 0) {
            chr.dropMessage(1, "拍卖上架失败：背包内没有足够的道具。");
            return;
        }
        if (AuctionService.countSellerSlots(chr.getAccountId()) >= 20) {
            c.sendPacket(message(MODE_LIST, ERR_NOT_ENOUGH_SLOT, 0));
            return;
        }
        // 保证金：197 ServerConfig.AUCTION_SHELF_MESO；s9 配置键缺失时默认 0（2000 是 197 参考值）。
        long shelfMeso = GameConfig.getServerLong("auction_shelf_meso");
        if (chr.getMeso() < shelfMeso) {
            chr.dropMessage(1, "拍卖上架失败：保证金不足。");
            return;
        }
        long expired = System.currentTimeMillis() + hours * 60L * 60L * 1000L;
        AuctionItem a = AuctionService.list(chr, item, quantity, meso, expired, bargain);
        if (a.getInventoryItemId() <= 0) {
            chr.dropMessage(1, "拍卖上架失败：数据保存失败。");
            return;
        }
        if (shelfMeso > 0) {
            chr.gainMeso(-shelfMeso, false);
        }
        InventoryManipulator.removeFromSlot(c, invType, slot, (short) quantity, false);
        c.sendPacket(message(MODE_LIST, 0, (int) a.getInventoryItemId()));
        log.info("[拍卖日志] [{}] 上架 itemId={} x{} 单价={} 到期={}",
                chr.getName(), itemId, quantity, meso, expired);
    }

    /** 模式 12：下架道具（197 AuctionHandler:163-195）。读包：int invId。 */
    private void handleTakeDown(Client c, Character chr, InPacket p) {
        if (p.available() < 4) {
            return;
        }
        int invId = p.readInt();
        AuctionItem a = AuctionService.findByInventoryId(invId);
        if (a == null || a.getAccountId() != chr.getAccountId()) {
            c.sendPacket(message(MODE_TAKE_DOWN, ERR_ITEM_NOT_EXIST, invId));
            return;
        }
        if (a.getStatus() != AuctionService.STATUS_SELLING) {
            chr.dropMessage(1, "下架失败：该道具已被购买或已下架。");
            return;
        }
        if (!AuctionService.takeDown(invId, chr.getAccountId())) {
            c.sendPacket(message(MODE_TAKE_DOWN, ERR_ITEM_NOT_EXIST, invId));
            return;
        }
        c.sendPacket(message(MODE_TAKE_DOWN, 0, invId));
        c.sendPacket(completePacket(AuctionService.loadComplete(chr.getAccountId())));
        log.info("[拍卖日志] [{}] 下架 invId={} itemId={}", chr.getName(), invId, a.getItemId());
    }

    /** 模式 20：购买道具（197 AuctionHandler:196-242）。读包：int invId / long price。 */
    private void handleBuy(Client c, Character chr, InPacket p) {
        if (p.available() < 12) {
            return;
        }
        int invId = p.readInt();
        long payMeso = p.readLong();
        AuctionItem before = AuctionService.findByInventoryId(invId);
        if (before == null) {
            c.sendPacket(message(MODE_BUY, ERR_ITEM_NOT_EXIST, invId));
            return;
        }
        if (chr.getMeso() < payMeso) {
            c.sendPacket(message(MODE_BUY, ERR_NOT_ENOUGH_MESO, invId));
            return;
        }
        BuyResult r = AuctionService.buy(invId, payMeso, chr);
        if (!r.isOk()) {
            c.sendPacket(message(MODE_BUY, r.getCode(), invId));
            return;
        }
        chr.gainMeso(-payMeso, false);
        c.sendPacket(buyResultPacket(r.getCode(), payMeso, invId));
        c.sendPacket(message(MODE_BUY, 0, invId));
        c.sendPacket(completePacket(AuctionService.loadComplete(chr.getAccountId())));
        log.info("[拍卖日志] [{}] 购买 invId={} itemId={} x{} 花费={} 卖家={}",
                chr.getName(), invId, before.getItemId(), before.getQuantity(), payMeso, before.getOwnerName());
    }

    /** 模式 30：领取报酬（197 AuctionHandler:297-335）。读包：197 读 13 个字段，本版只读 invId 并跳过其余。 */
    private void handleClaimReward(Client c, Character chr, InPacket p) {
        if (p.available() < 4) {
            return;
        }
        int invId = p.readInt();
        AuctionItem a = AuctionService.findByInventoryId(invId);
        if (a == null || a.getAccountId() != chr.getAccountId() || a.getBid() <= 0) {
            c.sendPacket(message(MODE_CLAIM_REWARD, ERR_ITEM_NOT_EXIST, invId));
            return;
        }
        // 197 税额公式：afterTax = bid*0.95 + 2000；本版同式，但 long 运算避免浮点误差。
        long afterTax = a.getBid() * 95L / 100L + 2000L;
        if (!AuctionService.claimReward(invId, chr.getAccountId())) {
            c.sendPacket(message(MODE_CLAIM_REWARD, ERR_ITEM_NOT_EXIST, invId));
            return;
        }
        chr.gainMeso(afterTax, false);
        c.sendPacket(message(MODE_CLAIM_REWARD, 0, invId));
        c.sendPacket(completePacket(AuctionService.loadComplete(chr.getAccountId())));
        log.info("[拍卖日志] [{}] 领取报酬 invId={} 金额={}", chr.getName(), invId, afterTax);
    }

    /** 模式 31：领取物品（197 AuctionHandler:336-419）。读包：int invId。 */
    private void handleClaimItem(Client c, Character chr, InPacket p) {
        if (p.available() < 4) {
            return;
        }
        int invId = p.readInt();
        AuctionItem a = AuctionService.findByInventoryId(invId);
        if (a == null) {
            c.sendPacket(message(MODE_CLAIM_ITEM, ERR_ITEM_NOT_EXIST, invId));
            return;
        }
        Item item = AuctionService.restoreItem(a);
        InventoryType invType = item.getInventoryType();
        if (invType == null || chr.getInventory(invType).isFull()) {
            c.sendPacket(message(MODE_CLAIM_ITEM, ERR_INVENTORY_FULL, invId));
            return;
        }
        if (!AuctionService.claimItem(invId, chr.getAccountId())) {
            c.sendPacket(message(MODE_CLAIM_ITEM, ERR_ITEM_NOT_EXIST, invId));
            return;
        }
        InventoryManipulator.addFromDrop(c, item, false);
        c.sendPacket(message(MODE_CLAIM_ITEM, 0, invId));
        c.sendPacket(completePacket(AuctionService.loadComplete(chr.getAccountId())));
        log.info("[拍卖日志] [{}] 领取物品 invId={} itemId={} x{}",
                chr.getName(), invId, a.getItemId(), a.getQuantity());
    }

    /** 模式 40/41：首页/行情搜索（197 AuctionHandler:420-455）。读包：byte unk / int state / str1 / str2。 */
    private void handleSearch(Client c, Character chr, InPacket p, boolean quotes) {
        if (p.available() < 1 + 4) {
            return;
        }
        p.readByte();  // 197 unk2
        p.readInt();   // 197 state2
        String str1 = readAscii(p);
        String str2 = readAscii(p);
        List<AuctionItem> src = quotes ? AuctionService.loadQuotes() : AuctionService.loadSelling();
        List<AuctionItem> filter = AuctionService.search(src, str1, str2);
        c.sendPacket(listPacket(filter, quotes ? MODE_SEARCH_QUOTES : MODE_SEARCH_HOME));
    }

    // ------------------------------------------------------------------------
    // 未实现的 5 种模式：明确 TODO
    // ------------------------------------------------------------------------

    /**
     * TODO（模式 1 离开拍卖）：197 依赖 World.ChannelChange_Data + AuctionServer.getPlayerStorage()
     * + c.updateLoginState + getChannelChange，s9 需改用 ChannelServer/PlayerStorage 对应 API。
     * TODO（模式 11 重新上架）：197 把旧条目 type=9 + 新插一条 type=0 + 扣保证金，需补事务。
     * TODO（模式 21 购买数量）：197 按 count 拆分子条目（type=-1），需 DB 事务保证不超卖。
     * TODO（模式 50 出售窗口 / 51 完成窗口）：数据层已有 loadSellingByAccount/loadComplete，
     *      客户端 UI 尚未注册对应 opcode，先回空包占位，待 lead 完成 UI 后补发包。
     */
    private void todoMode(String name, int mode, Client c, Character chr) {
        log.info("[拍卖] 模式 {} ({}) 本版未实现，先回空包占位（chr={}）", mode, name, chr.getName());
        c.sendPacket(message(mode, 0, 0));
    }

    // ------------------------------------------------------------------------
    // 组包（私有协议，字段顺序自洽；与 197 MTS_OPERATION 不同）
    // ------------------------------------------------------------------------

    /** 通用模式消息：short opcode + int mode + int code + int invId。 */
    private static Packet message(int mode, int code, int invId) {
        OutPacket p = OutPacket.create(SendOpcode.AUCTION_MESSAGE);
        p.writeInt(mode);
        p.writeInt(code);
        p.writeInt(invId);
        return p;
    }

    /** 列表包：int subMode + int count + ×{long invId, int status, int itemId, int qty, long meso, long expire, string owner}。 */
    private static Packet listPacket(List<AuctionItem> items, int subMode) {
        OutPacket p = OutPacket.create(SendOpcode.AUCTION_LIST);
        p.writeInt(subMode);
        p.writeInt(items.size());
        for (AuctionItem a : items) {
            writeItemBrief(p, a);
        }
        return p;
    }

    /** 完成窗口包：int count + ×{long invId, int status, int itemId, int qty, long bid}。 */
    private static Packet completePacket(List<AuctionItem> items) {
        OutPacket p = OutPacket.create(SendOpcode.AUCTION_COMPLETE_LIST);
        p.writeInt(items.size());
        for (AuctionItem a : items) {
            p.writeLong(a.getInventoryItemId());
            p.writeInt(a.getStatus());
            p.writeInt(a.getItemId());
            p.writeInt(a.getQuantity());
            p.writeLong(a.getBid());
        }
        return p;
    }

    /** 购买反馈：int code + long price + int invId。 */
    private static Packet buyResultPacket(int code, long price, int invId) {
        OutPacket p = OutPacket.create(SendOpcode.AUCTION_BUY_RESULT);
        p.writeInt(code);
        p.writeLong(price);
        p.writeInt(invId);
        return p;
    }

    /** 条目简表：invId/status/itemId/quantity/单价/到期/卖家名。 */
    private static void writeItemBrief(OutPacket p, AuctionItem a) {
        p.writeLong(a.getInventoryItemId());
        p.writeInt(a.getStatus());
        p.writeInt(a.getItemId());
        p.writeInt(a.getQuantity());
        p.writeLong(a.getMeso());
        p.writeLong(a.getExpiredDate());
        p.writeString(a.getOwnerName());
    }

    /** 读取 Maple 风格 ASCII 字符串（short 长度 + 字节），s9 InPacket.readString() 已含长度头。 */
    private static String readAscii(InPacket p) {
        if (p.available() < 2) {
            return "";
        }
        return p.readString();
    }
}
