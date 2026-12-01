package org.gms.net.packet;

import org.gms.net.opcodes.SendOpcode;
import org.gms.service.mesomarket.MesoMarketOrder;
import org.gms.service.mesomarket.MesoMarketStore;

import java.util.List;

/**
 * 金币市场回包（282 stub 自研接包层；282 jar 的 MesoMarketPacket 只有 open(8) 窗口包，见
 * HARD-EVIDENCE.md:13，业务回包全部自己设计）。
 *
 * <p>opcode 经 lead 与客户端 subagent 对齐（2026-12-01）：
 * <ul>
 *   <li>{@link SendOpcode#MESO_MARKET_BOOK}(0x3763)：int lastPrice + short buyCount +
 *       ×{long price,long qty,int orders} + short sellCount + ×{...}。</li>
 *   <li>{@link SendOpcode#MESO_MARKET_RESULT}(0x3764)：int mode + int code + string message。</li>
 *   <li>{@link SendOpcode#MESO_MARKET_ORDERS}(0x3765)：int count +
 *       ×{long id,int buy,long price,long count,long tradeCount,long pendingMeso,
 *       long pendingPoints,string state}。</li>
 * </ul>
 * 所有 count 字段先写后逐条写，长度自洽；客户端按此顺序解析。
 */
public final class MesoMarketPacket {

    private MesoMarketPacket() {
    }

    /** 操作回执：mode 回显 + code（0 成功 / 非0 失败）+ 中文 message。 */
    public static Packet result(int mode, int code, String message) {
        OutPacket p = OutPacket.create(SendOpcode.MESO_MARKET_RESULT);
        p.writeInt(mode);
        p.writeInt(code);
        p.writeString(message == null ? "" : message);
        return p;
    }

    /**
     * 挂单簿快照（对应 282 describeBook / Store.book）：最近成交价 + 卖盘档位 + 买盘档位。
     * 卖盘 ASC（低价在前）、买盘 DESC（高价在前），与 282 book(worldId,buy,depth) 排序一致。
     */
    public static Packet book(long lastPrice,
                              List<MesoMarketStore.PriceLevel> buyLevels,
                              List<MesoMarketStore.PriceLevel> sellLevels) {
        OutPacket p = OutPacket.create(SendOpcode.MESO_MARKET_BOOK);
        p.writeLong(lastPrice);
        p.writeShort(buyLevels.size());
        for (MesoMarketStore.PriceLevel lv : buyLevels) {
            writeLevel(p, lv);
        }
        p.writeShort(sellLevels.size());
        for (MesoMarketStore.PriceLevel lv : sellLevels) {
            writeLevel(p, lv);
        }
        return p;
    }

    /** 单档位：long price + long qty + int orders。 */
    private static void writeLevel(OutPacket p, MesoMarketStore.PriceLevel lv) {
        p.writeLong(lv.price());
        p.writeLong(lv.count());
        p.writeInt(lv.orders());
    }

    /** 我的订单列表（对应 282 myOrders / Store.ordersOf）。 */
    public static Packet orders(List<MesoMarketOrder> orders) {
        OutPacket p = OutPacket.create(SendOpcode.MESO_MARKET_ORDERS);
        p.writeInt(orders.size());
        for (MesoMarketOrder o : orders) {
            p.writeLong(o.id());
            p.writeInt(o.buy() ? 1 : 0);
            p.writeLong(o.price());
            p.writeLong(o.count());
            p.writeLong(o.tradeCount());
            p.writeLong(o.pendingMeso());
            p.writeLong(o.pendingPoints());
            p.writeString(o.state());
        }
        return p;
    }
}
