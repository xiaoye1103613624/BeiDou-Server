package org.gms.service.mesomarket;

import org.gms.client.Character;
import org.gms.client.Client;
import org.gms.config.GameConfig;
import org.gms.net.server.Server;
import org.gms.server.CashShop;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.sql.SQLException;
import java.text.NumberFormat;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.locks.ReentrantLock;

/**
 * 金币市场业务服务（照搬 282 jar {@code net.swordie.ms.world.tms282.mesomarket.MesoMarketService}）。
 *
 * <p><b>字节码依据（evidence/javap/MesoMarketService.javap.txt，逐方法）</b>：
 * <ol>
 *   <li>{@link #place} :42-407 —— enabled 守卫 → 非 null character/user → min/max price、count 校验
 *       → multiplyExact(price,count) 金额（溢出回「金额过大」）→ LOCK + synchronized 串行 →
 *       countCreatedToday/dailyOrderLimit、countOpen/maxOpenOrders 校验 →
 *       买单扣枫币（上限 499999999999）/卖单扣 MaplePoint（→ 本端 cashShop MAPLE_POINT）→
 *       Store.placeAndMatch → 失败 refundEscrow → 成功 notifyMakers + 拼回执 + claimInternal。</li>
 *   <li>{@link #refundEscrow} :409-442 —— buy ? addMoney : addMaplePoints，异常吞掉并 WARN。</li>
 *   <li>{@link #cancel} :443-540 —— LOCK 串行 → Store.cancel → claimInternal。</li>
 *   <li>{@link #claim} :541-593 —— LOCK 串行 → claimInternal，空则提示。</li>
 *   <li>{@link #claimInternal} :594-752 —— 计算可容纳额度 → Store.claim → 发点券/枫币 →
 *       发失败 compensate（Store.restorePending）→ 拼回执 + deferred 提示。</li>
 *   <li>{@link #compensate} :753-781 —— catch 中 restorePending(firstOrderId, meso, points)。</li>
 *   <li>{@link #notifyMakers} :782-831 —— 遍历 fills，在线 maker 发成交通知。</li>
 *   <li>{@link #onFieldEntry} :832-901 —— enabled 守卫 → claimInternal，有结果 chatMessage。</li>
 *   <li>{@link #describeBook} :902-1048 / {@link #myOrders} :1049-1064 —— book/ordersOf 查询。</li>
 * </ol>
 *
 * <p><b>本端映射（s9 与 282 的 API 差异，非臆造，均已查源码）</b>：
 * <ul>
 *   <li>282 {@code Char.getUser()/User.getId()} → s9 {@code Character.getAccountId()}（Character.java:127 @Getter）。</li>
 *   <li>282 {@code Char.getMoney()/addMoney()/deductMoney()} → s9 {@code Character.getMeso()/gainMeso()}（Character.java:5279/3346）。</li>
 *   <li>282 {@code User.getMaplePoints()/addMaplePoints()/deductMaplePoints()} → s9
 *       {@code Character.getCashShop().getCash(CashShop.MAPLE_POINT)/gainCash(...)}
 *       （CashShop.java:279/289，GiveService.java:433-445 同口径）。</li>
 *   <li>282 全局 ECONOMY_MONITOR + synchronized(char) → 本端以静态 {@link #LOCK} ReentrantLock
 *       串行（用户要求 cancel 用 ReentrantLock；单 JVM 内等价，避免死锁用单一锁）。</li>
 *   <li>282 金额上限 499999999999L、点数上限 Integer.MAX_VALUE 照搬；枫币上限本端 DB BIGINT，
 *       sendPacket 侧 Character 已饱和钳制（Character.java:3350-3360），不会溢出。</li>
 * </ul>
 *
 * <p>配置默认关闭（MesoMarketConfig.SAFE_DEFAULTS.enabled=false），未配置时所有入口安全 no-op。
 */
public final class MesoMarketService {

    private static final Logger log = LoggerFactory.getLogger(MesoMarketService.class);

    /** 282 MesoMarketService.LOCK（javap:3）：全局串行锁，避免同账号并发上下架/领取。 */
    public static final ReentrantLock LOCK = new ReentrantLock();

    /** 282 place 枫币托管上限（javap:277-282）：money > 499999999999 - gross 视为溢出。 */
    private static final long MESO_CAP = 499_999_999_999L;
    /** 282 claimInternal 枫币可容纳上限（javap:594-602）。 */
    private static final long CLAIM_MESO_CAP = 499_999_999_999L;
    /** 282 claimInternal 点数可容纳上限（javap:594-602）：Integer.MAX_VALUE。 */
    private static final long CLAIM_POINTS_CAP = Integer.MAX_VALUE;

    private MesoMarketService() {
    }

    /**
     * 业务回执（接包层据此决定 code，不再靠中文消息内容猜成功失败）。
     * <p>282 原方法返回 String 直接 chatMessage；本端接包层要回包 code，故加一层薄封装，
     * message 字段与 282 原文一致，ok 由各分支显式给出。
     */
    public static final class Result {
        private final boolean ok;
        private final String message;

        private Result(boolean ok, String message) {
            this.ok = ok;
            this.message = message;
        }

        public static Result ok(String message) { return new Result(true, message); }
        public static Result fail(String message) { return new Result(false, message); }
        public boolean ok() { return ok; }
        public String message() { return message; }
    }

    /** 282 config()（javap:11-14）：实时读配置，支持热更。 */
    public static MesoMarketConfig config() {
        return MesoMarketConfig.get();
    }

    /** 282 fmt(long)（javap:16-22）：千分位格式化，用于回执。 */
    public static String fmt(long value) {
        return NumberFormat.getIntegerInstance(Locale.CHINESE).format(value);
    }

    /**
     * 上架（282 place javap:42-407）。
     *
     * @param chr   角色
     * @param buy   true=买入挂单（托管枫币 price*count），false=卖出挂单（托管卖点券 MaplePoint）
     * @param price 单价
     * @param count 数量
     * @return 中文回执（成功含订单号/成交量/待领；失败含原因）
     */
    public static Result place(Character chr, boolean buy, long price, long count) {
        MesoMarketConfig cfg = config();
        if (!cfg.enabled()) {
            return Result.fail("金币市场目前处于暂停中。"); // 282 javap:49
        }
        if (chr == null || chr.getClient() == null) {
            return Result.fail("无法读取角色资料。"); // 282 javap:56
        }
        // 282 javap:58-115：price/count 范围校验
        if (price < cfg.minPrice() || price > cfg.maxPrice()) {
            return Result.fail("价格必须在 " + fmt(cfg.minPrice()) + " ~ " + fmt(cfg.maxPrice()) + " 之间。");
        }
        if (count < cfg.minCount() || count > cfg.maxCount()) {
            return Result.fail("数量必须在 " + fmt(cfg.minCount()) + " ~ " + fmt(cfg.maxCount()) + " 之间。");
        }
        long gross;
        try {
            gross = Math.multiplyExact(price, count); // 282 javap:116-131：金额溢出守卫
        } catch (ArithmeticException e) {
            return Result.fail("金额过大。"); // 282 javap:129
        }
        int userId = chr.getAccountId(); // 282 javap:132-136：Char.getUser().getId()

        LOCK.lock(); // 282 javap:150-153：LOCK.lock()
        try {
            // 282 javap:156-241：每日下单数 / 最大挂单数（SQLException 回「暂无法使用」）
            try {
                if (MesoMarketStore.countCreatedToday(userId) >= cfg.dailyOrderLimit()) {
                    return Result.fail("今日挂单已达上限 " + cfg.dailyOrderLimit() + " 笔。");
                }
                if (MesoMarketStore.countOpen(userId) >= cfg.maxOpenOrdersPerAccount()) {
                    return Result.fail("挂单已达上限 " + cfg.maxOpenOrdersPerAccount() + " 笔。");
                }
            } catch (SQLException e) {
                log.warn("[金币市场] 上架前计数查询失败 user={}: {}", userId, e.toString());
                return Result.fail("市场暂时无法使用，请稍后再试。"); // 282 javap:254
            }

            // 282 javap:273-406：买单托管枫币 / 卖单托管 MaplePoint
            if (buy) {
                if (gross > MESO_CAP || chr.getMeso() < gross) {
                    return Result.fail("枫币不足，需要 " + fmt(gross) + " 枫币。");
                }
                try {
                    chr.gainMeso(-gross, false); // 282 javap:323-329：deductMoney + saveToSQL
                    chr.saveCharToDB();
                } catch (RuntimeException e) {
                    log.warn("[金币市场] 托管枫币失败 user={} gross={}: {}", userId, gross, e.toString());
                    return Result.fail("金币托管发生错误，请稍后再试。");
                }
            } else {
                CashShop cashShop = chr.getCashShop();
                if (cashShop == null || cashShop.getCash(CashShop.MAPLE_POINT) < count) {
                    return Result.fail("抵用券不足，需要 " + fmt(count) + " 抵用券。");
                }
                try {
                    cashShop.gainCash(CashShop.MAPLE_POINT, -(int) Math.min(count, Integer.MAX_VALUE));
                    chr.saveCharToDB(); // 282 javap:375-383：deductMaplePoints，本端持久化点券变更
                } catch (RuntimeException e) {
                    log.warn("[金币市场] 托管抵用券失败 user={} count={}: {}", userId, count, e.toString());
                    return Result.fail("金币托管发生错误，请稍后再试。");
                }
            }

            int worldId = chr.getWorld(); // 282 javap:407-413：worldId(chr)
            MesoMarketStore.PlaceResult result;
            try {
                result = MesoMarketStore.placeAndMatch(cfg, worldId, userId, chr.getId(), buy, price, count);
            } catch (SQLException | RuntimeException e) {
                // 282 javap:434-502：DB 失败 → refundEscrow 原路退还 → 回执
                refundEscrow(chr, buy, gross, count);
                return Result.fail("上架失败，托管已退回，请稍后再试。");
            }

            notifyMakers(result.fills()); // 282 javap:503-508
            StringBuilder sb = new StringBuilder();
            sb.append(buy ? "已登记收购委托 #" : "已登记出售委托 #")
                    .append(result.orderId()).append("，数量 ").append(fmt(count))
                    .append("，单价 ").append(fmt(price)).append(" 枫币。"); // 282 javap:511-574
            long filled = result.filled(); // 282 javap:575-584
            if (filled > 0) {
                sb.append("\r\n已成交 ").append(fmt(filled)).append(" 个");
                if (filled < count) {
                    sb.append("，剩余 ").append(fmt(count - filled)).append(" 个继续挂单");
                }
                sb.append('。');
            }
            String claimMsg = claimInternal(chr); // 282 javap:650-673
            if (claimMsg != null) {
                sb.append("\r\n").append(claimMsg);
            }
            log.info("[金币市场] 上架成功 chr={} orderId={} buy={} price={} count={} filled={}",
                    chr.getName(), result.orderId(), buy, price, count, filled);
            return Result.ok(sb.toString());
        } finally {
            LOCK.unlock(); // 282 javap:681-695
        }
    }

    /** 282 refundEscrow（javap:409-442）：DB 失败原路退还枫币/抵用券。 */
    private static void refundEscrow(Character chr, boolean buy, long meso, long count) {
        try {
            if (buy) {
                chr.gainMeso(meso, false);
                chr.saveCharToDB();
            } else {
                CashShop cashShop = chr.getCashShop();
                if (cashShop != null) {
                    cashShop.gainCash(CashShop.MAPLE_POINT, (int) Math.min(count, Integer.MAX_VALUE));
                    chr.saveCharToDB();
                }
            }
            log.warn("[金币市场] 托管退回 chr={} buy={} meso={} points={}", chr.getName(), buy, meso, count);
        } catch (RuntimeException e) {
            // 282 javap:425-437：异常仅打印，不覆盖原错误
            log.error("[金币市场] 托管退回失败 chr={} buy={} meso={} points={}: {}",
                    chr.getName(), buy, meso, count, e.toString());
        }
    }

    /** 282 cancel（javap:443-540）：撤单 + 立即尝试领取。 */
    public static Result cancel(Character chr, long orderId) {
        LOCK.lock();
        try {
            MesoMarketOrder order;
            try {
                order = MesoMarketStore.cancel(chr.getId(), orderId); // 282 javap:17-25
            } catch (SQLException e) {
                log.warn("[金币市场] 撤单查询失败 orderId={}: {}", orderId, e.toString());
                return Result.fail("撤单失败，请稍后再试。"); // 282 javap:112
            }
            if (order == null) {
                return Result.fail("委托 #" + orderId + " 不存在或无法撤销。"); // 282 javap:32-38
            }
            String head = "委托 #" + orderId + " 已撤销。"; // 282 javap:54-60
            String claimMsg = claimInternal(chr); // 282 javap:62-87
            log.info("[金币市场] 撤单成功 chr={} orderId={}", chr.getName(), orderId);
            return Result.ok(claimMsg == null ? head : head + " " + claimMsg);
        } finally {
            LOCK.unlock();
        }
    }

    /**
     * 282 claim（javap:541-593）：对外领取入口，空则提示「目前没有可领取的金币或点数」。
     */
    public static Result claim(Character chr) {
        LOCK.lock();
        try {
            String msg = claimInternal(chr);
            return msg == null ? Result.fail("目前没有可领取的枫币或点数。") : Result.ok(msg); // 282 javap:25-32
        } finally {
            LOCK.unlock();
        }
    }

    /**
     * 282 claimInternal（javap:594-752）：计算领取容量 → Store.claim 行锁领取 →
     * 发抵用券/枫币 → 失败 compensate → 拼回执 + deferred 提示。
     */
    private static String claimInternal(Character chr) {
        CashShop cashShop = chr.getCashShop();
        if (cashShop == null) {
            return null; // 282 javap:5-10：user==null → null
        }
        long mesoRoom = Math.max(0, CLAIM_MESO_CAP - chr.getMeso());              // 282 javap:11-23
        long pointsRoom = Math.max(0, CLAIM_POINTS_CAP - cashShop.getCash(CashShop.MAPLE_POINT)); // 282 javap:24-37

        MesoMarketStore.Claim claim;
        try {
            claim = MesoMarketStore.claim(chr.getId(), mesoRoom, pointsRoom); // 282 javap:39-49
        } catch (SQLException e) {
            log.warn("[金币市场] 领取查询失败 chr={}: {}", chr.getName(), e.toString());
            return "领取失败，请稍后再试。"; // 282 javap:63-66
        }
        if (claim.empty()) {
            return null; // 282 javap:67-92
        }

        StringBuilder sb = new StringBuilder();
        if (claim.points() > 0) {
            try {
                cashShop.gainCash(CashShop.MAPLE_POINT, (int) Math.min(claim.points(), Integer.MAX_VALUE));
                chr.saveCharToDB();
                sb.append("领取 ").append(fmt(claim.points())).append(" 点抵用券"); // 282 javap:102-147
            } catch (RuntimeException e) {
                compensate(claim, 0, claim.points()); // 282 javap:151-164
                sb.append("点数发放失败，已回滚待领");
            }
        }
        if (claim.meso() > 0) {
            try {
                chr.gainMeso(claim.meso(), false); // 282 javap:183-192：addMoney + saveToSQL
                chr.saveCharToDB();
                if (sb.length() > 0) {
                    sb.append("，");
                }
                sb.append("领取 ").append(fmt(claim.meso())).append(" 枫币。"); // 282 javap:196-240
            } catch (RuntimeException e) {
                compensate(claim, claim.meso(), 0); // 282 javap:244-257
                sb.append("枫币发放失败，已回滚待领");
            }
        }
        if (claim.mesoDeferred()) {
            if (sb.length() > 0) {
                sb.append("，");
            }
            sb.append("枫币超出携带上限，保留待领"); // 282 javap:266-302
        }
        if (claim.pointsDeferred()) {
            if (sb.length() > 0) {
                sb.append("，");
            }
            sb.append("点数超出上限，保留待领"); // 282 javap:303-339
        }
        return sb.toString();
    }

    /** 282 compensate（javap:753-781）：发奖失败时把 pending 退回订单。 */
    private static void compensate(MesoMarketStore.Claim claim, long meso, long points) {
        if (claim.orderIds() == null || claim.orderIds().isEmpty()) {
            return;
        }
        try {
            MesoMarketStore.restorePending(claim.orderIds().get(0), meso, points); // 282 javap:0-19
        } catch (SQLException | RuntimeException e) {
            log.error("[金币市场] 补偿回滚失败 orderIds={} meso={} points={}: {}",
                    claim.orderIds(), meso, points, e.toString()); // 282 javap:23-51
        }
    }

    /** 282 notifyMakers（javap:782-831）：在线 maker 收到成交通知。 */
    private static void notifyMakers(List<MesoMarketStore.Fill> fills) {
        for (MesoMarketStore.Fill fill : fills) {
            try {
                // 282 javap:26-47：Server.get().getChars().get(makerCharacterId) 全局角色表。
                // s9 无单一全局 getChars()，等价实现为遍历所有 world 的 PlayerStorage（Server.java:580 同款）。
                Character maker = null;
                for (var world : Server.getInstance().getWorlds()) {
                    maker = world.getPlayerStorage().getCharacterById(fill.makerCharacterId());
                    if (maker != null) {
                        break;
                    }
                }
                if (maker != null && maker.getClient() != null && maker.getClient().isLoggedIn()) {
                    String side = fill.makerIsBuy() ? "收购已成交" : "出售已成交"; // 282 javap:59-80
                    maker.message("[金币市场] " + side + " #" + fill.makerId()
                            + "，数量 " + fmt(fill.count()) + "，单价 " + fmt(fill.price()) + " 枫币。");
                }
            } catch (RuntimeException e) {
                log.warn("[金币市场] 成交通知失败 makerChar={}: {}", fill.makerCharacterId(), e.toString());
            }
        }
    }

    /**
     * 282 onFieldEntry（javap:832-901）：进场自动领取（用户要求「进场恢复挂单」），
     * 实际 282 字节码只做 claimInternal + chatMessage，挂单本身在 DB 里天然恢复，本端照搬。
     */
    public static void onFieldEntry(Character chr) {
        if (chr == null || !config().enabled()) {
            return; // 282 javap:0-13
        }
        LOCK.lock();
        try {
            String msg = claimInternal(chr);
            if (msg != null) {
                chr.message("[金币市场] " + msg); // 282 javap:35-46
            }
        } catch (RuntimeException e) {
            log.warn("[金币市场] 进场领取失败 chr={}: {}", chr.getName(), e.toString());
        } finally {
            LOCK.unlock();
        }
    }

    /** 282 describeBook（javap:902-1048）： book 快照（买/卖盘+税率+最近成交价）。 */
    public static String describeBook(Character chr) {
        MesoMarketConfig cfg = config();
        int worldId = chr == null ? 0 : chr.getWorld();
        StringBuilder sb = new StringBuilder();
        sb.append("[金币市场] 税率 ").append(cfg.taxRate()).append("%（卖出方支付）\r\n");
        try {
            long last = MesoMarketStore.lastTradePrice(worldId);
            sb.append("最近成交：").append(last > 0 ? fmt(last) + " 枫币" : "暂无");
            sb.append("\r\n\r\n[r]出售委托（卖盘）\r\n");
            appendLevels(sb, MesoMarketStore.book(worldId, false, cfg.listDepth()));
            sb.append("#b收购委托（买盘）#k\r\n");
            appendLevels(sb, MesoMarketStore.book(worldId, true, cfg.listDepth()));
        } catch (SQLException e) {
            log.warn("[金币市场] book 查询失败 world={}: {}", worldId, e.toString());
            return "市场暂时无法使用，请稍后再试。"; // 282 javap:338-348
        }
        return sb.toString();
    }

    /** 282 describeBook 的档位拼接（javap:116-330）。 */
    private static void appendLevels(StringBuilder sb, List<MesoMarketStore.PriceLevel> levels) {
        if (levels.isEmpty()) {
            sb.append("  暂无挂单\r\n");
        }
        for (MesoMarketStore.PriceLevel level : levels) {
            sb.append("  ").append(fmt(level.price())).append(" 枫币 × ")
                    .append(fmt(level.count())).append(" 个 / ").append(level.orders())
                    .append(" 笔\r\n");
        }
    }

    /** 282 myOrders（javap:1049-1064）：我的订单列表。 */
    public static List<MesoMarketOrder> myOrders(Character chr) {
        try {
            return MesoMarketStore.ordersOf(chr.getId());
        } catch (SQLException e) {
            log.warn("[金币市场] 我的订单查询失败 chr={}: {}", chr.getName(), e.toString());
            return List.of();
        }
    }

    /** 282 describeOrder（javap:1065-1169）：单条订单的中文描述。 */
    public static String describeOrder(MesoMarketOrder o) {
        String state = switch (o.state()) {
            case MesoMarketOrder.OPEN -> "挂单中";
            case MesoMarketOrder.FILLED -> "已完成";
            case MesoMarketOrder.CANCELLED -> "已取消";
            default -> o.state();
        };
        return "#" + o.id() + " " + (o.buy() ? "收购" : "出售")
                + " " + fmt(o.count()) + " 个 × " + fmt(o.price()) + " 枫币"
                + "（已成交 " + fmt(o.tradeCount()) + "，待领 " + fmt(o.pendingMeso())
                + " 枫币 / " + fmt(o.pendingPoints()) + " 点数，" + state + "）";
    }
}
