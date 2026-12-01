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
 * <b>2026-12-01 全量实现 13 种模式</b>：进入(0) / 离开(1) / 上架(10) / 重新上架(11) / 下架(12) /
 * 购买(20) / 数量购买(21) / 领取(30,31) / 搜索(40,41) / 出售窗口(50) / 完成窗口(51)。
 * 两处 197 实证纠错（原 TODO 注释写反，见 DEEP-AUDIT-ANSWER.md:16-17）：
 * 重新上架 = 旧条目 status 4→0 复活在售 + 新插 type9 历史快照；
 * 数量购买 = 原条目按 count 减量（减到 0 才置 -1 售罄）+ 新插 type2 子条目给买家。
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
                // 2026-12-01 补全 5 模式：各 case 独立，不触碰原 0/10/12/20/30/31/40/41 分支。
                case MODE_LEAVE -> handleLeave(c, chr);
                case MODE_RELIST -> handleRelist(c, chr, p);
                case MODE_BUY_COUNT -> handleBuyCount(c, chr, p);
                case MODE_SELL_WINDOW -> handleSellWindow(c, chr);
                case MODE_COMPLETE_WINDOW -> handleCompleteWindow(c, chr);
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

    // ------------------------------------------------------------------------
    // 2026-12-01 补全的 5 种模式（各自独立 case，不触碰已实现的 0/10/12/20/30/31/40/41）
    // ------------------------------------------------------------------------

    /**
     * 模式 1：离开拍卖。197 依赖 World.ChannelChange_Data + 跨进程 PlayerStorage 迁移，
     * s9 单机无拍卖子进程（DEEP-AUDIT-ANSWER.md:24），故语义重定义为「仅回成功确认」；
     * 面板关闭由客户端 BtExit/Esc 的 deactivate() 完成，不做频道迁移。不读额外字段。
     */
    private void handleLeave(Client c, Character chr) {
        c.sendPacket(message(MODE_LEAVE, 0, 0));
        log.info("[拍卖日志] [{}] 离开拍卖（单机语义：仅关闭面板，无频道迁移）", chr.getName());
    }

    /**
     * 模式 51：完成窗口（197 getCompleteItems）。组包 completePacket 已就绪（:337-348），
     * 直接下发该账号的完成列表（下架/购买/领取历史），由客户端 CompleteListHandler 落地。
     */
    private void handleCompleteWindow(Client c, Character chr) {
        c.sendPacket(completePacket(AuctionService.loadComplete(chr.getAccountId())));
        log.info("[拍卖日志] [{}] 请求完成窗口", chr.getName());
    }

    /**
     * 模式 50：出售窗口（197 getSellItems）。复用 writeItemBrief(:360-368) 组 AUCTION_SELL_LIST(0x3752)，
     * 格式 int count + ×{条目}（无 subMode，匹配客户端 AuctionSellListHandler:98 只读 count）。
     */
    private void handleSellWindow(Client c, Character chr) {
        c.sendPacket(sellPacket(AuctionService.loadSellingByAccount(chr.getAccountId())));
        log.info("[拍卖日志] [{}] 请求出售窗口", chr.getName());
    }

    /**
     * 模式 11：重新上架（197 AuctionHandler:148-152，纠错见 DEEP-AUDIT-ANSWER.md:16）。
     * 读包 int invId。语义：旧条目 status 4→0 复活在售 + 新插 type9 历史快照；
     * 保证金由本层扣（配置键 auction_shelf_meso，与 handleList:156-170 同口径）。
     * 事务在 AuctionService.relist 内单连接完成，失败统一回错误码。
     */
    private void handleRelist(Client c, Character chr, InPacket p) {
        if (p.available() < 4) {
            return;
        }
        int invId = p.readInt();
        AuctionItem a = AuctionService.findByInventoryId(invId);
        if (a == null || a.getAccountId() != chr.getAccountId()
                || a.getStatus() != AuctionService.STATUS_TAKEN_DOWN) {
            c.sendPacket(message(MODE_RELIST, ERR_ITEM_NOT_EXIST, invId));
            return;
        }
        long shelfMeso = GameConfig.getServerLong("auction_shelf_meso");
        if (chr.getMeso() < shelfMeso) {
            c.sendPacket(message(MODE_RELIST, ERR_NOT_ENOUGH_MESO, invId));
            return;
        }
        if (!AuctionService.relist(invId, chr.getAccountId())) {
            log.warn("[拍卖] 重新上架失败 invId={} chr={}", invId, chr.getName());
            c.sendPacket(message(MODE_RELIST, ERR_ITEM_NOT_EXIST, invId));
            return;
        }
        if (shelfMeso > 0) {
            chr.gainMeso(-shelfMeso, false);
        }
        c.sendPacket(message(MODE_RELIST, 0, invId));
        c.sendPacket(completePacket(AuctionService.loadComplete(chr.getAccountId())));
        log.info("[拍卖日志] [{}] 重新上架 invId={} itemId={} 保证金={}",
                chr.getName(), invId, a.getItemId(), shelfMeso);
    }

    /**
     * 模式 21：数量购买（197 AuctionHandler:273-280，纠错见 DEEP-AUDIT-ANSWER.md:17）。
     * 读包 int invId + int count + long unitPrice（单价，与 handleBuy 的 price 语义一致）。
     * 语义：原条目按 count 减量（减到 0 才置 -1 售罄）+ 新插 type2 子条目给买家；
     * 金额按 unitPrice*count 结算，防超卖由 AuctionService.buyCount 的条件 UPDATE 保证。
     */
    private void handleBuyCount(Client c, Character chr, InPacket p) {
        if (p.available() < 4 + 4 + 8) {
            return;
        }
        int invId = p.readInt();
        int count = p.readInt();
        long unitPrice = p.readLong();
        if (invId <= 0 || count <= 0 || unitPrice <= 0) {
            c.sendPacket(message(MODE_BUY_COUNT, ERR_ITEM_NOT_EXIST, invId));
            return;
        }
        AuctionItem before = AuctionService.findByInventoryId(invId);
        if (before == null) {
            c.sendPacket(message(MODE_BUY_COUNT, ERR_ITEM_NOT_EXIST, invId));
            return;
        }
        long totalPrice = unitPrice * count;
        if (chr.getMeso() < totalPrice) {
            c.sendPacket(message(MODE_BUY_COUNT, ERR_NOT_ENOUGH_MESO, invId));
            return;
        }
        BuyResult r = AuctionService.buyCount(invId, count, unitPrice, chr);
        if (!r.isOk()) {
            c.sendPacket(message(MODE_BUY_COUNT, r.getCode(), invId));
            return;
        }
        chr.gainMeso(-totalPrice, false);
        c.sendPacket(buyResultPacket(r.getCode(), totalPrice, invId));
        c.sendPacket(message(MODE_BUY_COUNT, 0, invId));
        c.sendPacket(completePacket(AuctionService.loadComplete(chr.getAccountId())));
        log.info("[拍卖日志] [{}] 数量购买 invId={} itemId={} x{} 单价={} 合计={}",
                chr.getName(), invId, before.getItemId(), count, unitPrice, totalPrice);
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

    /**
     * 出售窗口包（模式 50）：AUCTION_SELL_LIST(0x3752)，格式 int count + ×{条目简表}。
     * 与 listPacket 区别：无 subMode 字段；客户端 AuctionSellListHandler:98 只读一个 count。
     */
    private static Packet sellPacket(List<AuctionItem> items) {
        OutPacket p = OutPacket.create(SendOpcode.AUCTION_SELL_LIST);
        p.writeInt(items.size());
        for (AuctionItem a : items) {
            writeItemBrief(p, a);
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
