package org.gms.net.server.channel.handlers;

import org.gms.client.Character;
import org.gms.client.Client;
import org.gms.config.GameConfig;
import org.gms.net.AbstractPacketHandler;
import org.gms.net.packet.MesoMarketPacket;
import org.gms.net.packet.InPacket;
import org.gms.service.mesomarket.MesoMarketConfig;
import org.gms.service.mesomarket.MesoMarketOrder;
import org.gms.service.mesomarket.MesoMarketService;
import org.gms.service.mesomarket.MesoMarketStore;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.sql.SQLException;
import java.util.List;

/**
 * 金币市场请求处理器（接包层自研；282 原版 stub 只有 case3→open(8) 窗口包 / case21 空，见
 * HARD-EVIDENCE.md:13）。
 *
 * <p><b>模式约定（lead 2026-12-01 拍板，客户端 subagent 已对齐）</b>：
 * <pre>
 *   3  上架：byte isBuy + long price + long count
 *   21 撤单：long orderId
 *   22 领取：（无载荷）
 *   23 查询我的订单：（无载荷）
 *   24 查询挂单簿：（无载荷）
 * </pre>
 * 每个模式在读字段前都做逐字段 {@code available()} 守卫（AuctionHandler:131 同款），
 * 半包/畸形包直接丢弃，绝不越界读导致 Decoder 崩。
 *
 * <p><b>业务入口</b>：全部调用 {@link MesoMarketService}（282 字节码逐方法移植），
 * 本类只做「解包 → 调业务 → 组包回执」，不重复业务规则。
 * 配置默认关闭（{@link MesoMarketConfig#SAFE_DEFAULTS}），enabled=false 时所有模式回「暂停中」不落库。
 */
public final class MesoMarketHandler extends AbstractPacketHandler {

    private static final Logger log = LoggerFactory.getLogger(MesoMarketHandler.class);

    // 模式常量（lead 与客户端 subagent 对齐，2026-12-01）。
    private static final int MODE_PLACE = 3;
    private static final int MODE_CANCEL = 21;
    private static final int MODE_CLAIM = 22;
    private static final int MODE_MY_ORDERS = 23;
    private static final int MODE_BOOK = 24;

    /** 回执 code：0 成功 / 1 配置关闭 / 2 包体不足 / 3 业务/DB 异常 / 4 未知模式。 */
    private static final int CODE_OK = 0;
    private static final int CODE_DISABLED = 1;
    private static final int CODE_BAD_PACKET = 2;
    private static final int CODE_ERROR = 3;
    private static final int CODE_UNKNOWN_MODE = 4;

    @Override
    public void handlePacket(InPacket p, Client c) {
        final Character chr = c.getPlayer();
        if (chr == null) {
            return;
        }
        if (p.available() < 4) {
            return; // 无 mode 字段，静默丢弃
        }
        final int mode = p.readInt();

        // enabled=false 时零落库、零状态变更（用户拍板：避免未配置就开放）。
        if (!GameConfig.getServerBoolean("meso_market_enabled", false)) {
            c.sendPacket(MesoMarketPacket.result(mode, CODE_DISABLED, "金币市场目前处于暂停中。"));
            return;
        }

        try {
            switch (mode) {
                case MODE_PLACE -> handlePlace(c, chr, p);
                case MODE_CANCEL -> handleCancel(c, chr, p);
                case MODE_CLAIM -> handleClaim(c, chr);
                case MODE_MY_ORDERS -> handleMyOrders(c, chr);
                case MODE_BOOK -> handleBook(c, chr);
                default -> {
                    log.warn("[金币市场] 未知模式 chr={} mode={}", chr.getName(), mode);
                    c.sendPacket(MesoMarketPacket.result(mode, CODE_UNKNOWN_MODE, "未知的金市操作。"));
                }
            }
        } catch (RuntimeException e) {
            log.warn("[金币市场] 处理模式 {} 异常 chr={}: {}", mode, chr.getName(), e.toString());
            c.sendPacket(MesoMarketPacket.result(mode, CODE_ERROR, "金币市场操作失败，请稍后再试。"));
        }
    }

    /** 模式 3：上架。逐字段 available 守卫：1(isBuy)+8(price)+8(count)=17 字节。 */
    private void handlePlace(Client c, Character chr, InPacket p) {
        if (p.available() < 1 + 8 + 8) {
            c.sendPacket(MesoMarketPacket.result(MODE_PLACE, CODE_BAD_PACKET, "请求数据不完整。"));
            return;
        }
        boolean buy = p.readByte() != 0;
        long price = p.readLong();
        long count = p.readLong();
        log.info("[金币市场] 上架请求 chr={} buy={} price={} count={}", chr.getName(), buy, price, count);
        MesoMarketService.Result r = MesoMarketService.place(chr, buy, price, count);
        c.sendPacket(MesoMarketPacket.result(MODE_PLACE, r.ok() ? CODE_OK : CODE_ERROR, r.message()));
        if (r.ok()) {
            // 成功后同步下发最新订单列表，客户端即时重建。
            c.sendPacket(MesoMarketPacket.orders(MesoMarketService.myOrders(chr)));
        }
    }

    /** 模式 21：撤单。逐字段 available 守卫：8(orderId)。 */
    private void handleCancel(Client c, Character chr, InPacket p) {
        if (p.available() < 8) {
            c.sendPacket(MesoMarketPacket.result(MODE_CANCEL, CODE_BAD_PACKET, "请求数据不完整。"));
            return;
        }
        long orderId = p.readLong();
        log.info("[金币市场] 撤单请求 chr={} orderId={}", chr.getName(), orderId);
        MesoMarketService.Result r = MesoMarketService.cancel(chr, orderId);
        c.sendPacket(MesoMarketPacket.result(MODE_CANCEL, r.ok() ? CODE_OK : CODE_ERROR, r.message()));
        if (r.ok()) {
            c.sendPacket(MesoMarketPacket.orders(MesoMarketService.myOrders(chr)));
        }
    }

    /** 模式 22：领取（无载荷）。 */
    private void handleClaim(Client c, Character chr) {
        log.info("[金币市场] 领取请求 chr={}", chr.getName());
        MesoMarketService.Result r = MesoMarketService.claim(chr);
        c.sendPacket(MesoMarketPacket.result(MODE_CLAIM, r.ok() ? CODE_OK : CODE_ERROR, r.message()));
        if (r.ok()) {
            c.sendPacket(MesoMarketPacket.orders(MesoMarketService.myOrders(chr)));
        }
    }

    /** 模式 23：查询我的订单（无载荷）。 */
    private void handleMyOrders(Client c, Character chr) {
        try {
            List<MesoMarketOrder> orders = MesoMarketStore.ordersOf(chr.getId());
            c.sendPacket(MesoMarketPacket.orders(orders));
            log.info("[金币市场] 查询订单 chr={} count={}", chr.getName(), orders.size());
        } catch (SQLException e) {
            log.warn("[金币市场] 查询订单失败 chr={}: {}", chr.getName(), e.toString());
            c.sendPacket(MesoMarketPacket.result(MODE_MY_ORDERS, CODE_ERROR, "查询失败，请稍后再试。"));
        }
    }

    /** 模式 24：查询挂单簿（无载荷）。数据口径 = 282 describeBook / Store.book。 */
    private void handleBook(Client c, Character chr) {
        try {
            int worldId = chr.getWorld();
            long lastPrice = MesoMarketStore.lastTradePrice(worldId);
            int depth = MesoMarketConfig.get().listDepth();
            List<MesoMarketStore.PriceLevel> buys = MesoMarketStore.book(worldId, true, depth);
            List<MesoMarketStore.PriceLevel> sells = MesoMarketStore.book(worldId, false, depth);
            c.sendPacket(MesoMarketPacket.book(lastPrice, buys, sells));
            log.info("[金币市场] 查询挂单簿 chr={} world={} lastPrice={} buyLevels={} sellLevels={}",
                    chr.getName(), worldId, lastPrice, buys.size(), sells.size());
        } catch (SQLException e) {
            log.warn("[金币市场] 查询挂单簿失败 chr={}: {}", chr.getName(), e.toString());
            c.sendPacket(MesoMarketPacket.result(MODE_BOOK, CODE_ERROR, "查询失败，请稍后再试。"));
        }
    }
}
