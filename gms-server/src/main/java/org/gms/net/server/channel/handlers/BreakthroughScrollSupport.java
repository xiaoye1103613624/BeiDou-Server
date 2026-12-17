/*
 * BreakthroughScrollSupport — 197 TMS280 武器伤害上限突破石（体系A）服务端实现。
 *
 * 证据（197 原版 src，逐行）：
 *   constants/ItemConstants.java:1078-1091  isAddLimitBreakScroll(2614082) / isLimitBreakScroll(itemId/100==26140)
 *   handling/channel/handler/ItemScrollHandler.java:181-203  仅武器 + 附加型一次性 + 普通型上限校验
 *   server/MapleItemInformationProvider.java:2493-2620  成功率/增量/写入 Equip.limitBreak|addLimitPoint
 *   server/MapleItemInformationProvider.java:3774-3778  increment 来源 WZ info/incALB
 *   configs/ServerConfig.java:205-206  CHANNEL_PLAYER_LIMITBREAK=5000000
 *
 * 本端简化（因 s9 无 197 的账号 502739 能量系统、且当前 WZ 未迁 26140xx）：
 *   - 增量/success 使用 197 WZ 实测常量表（2614000/1/2）；其他 26140xx 走 getEquipStats("success")，
 *     incALB 未知时按 0（不可用），避免臆造数值。
 *   - 极限突破石 2614082 用装备自身 addLimitNum 做「每角色一次」幂等（不再引入账号 502739）。
 *   - 消耗语义照 197 ItemScrollHandler.java:392-411：无论成功失败都扣 1 个。
 */
package org.gms.net.server.channel.handlers;

import org.gms.client.Client;
import org.gms.client.Character;
import org.gms.client.inventory.Equip;
import org.gms.client.inventory.InventoryType;
import org.gms.client.inventory.Item;
import org.gms.client.inventory.manipulator.InventoryManipulator;
import org.gms.constants.inventory.ItemConstants;
import org.gms.server.ItemInformationProvider;
import org.gms.util.PacketCreator;
import org.gms.util.Randomizer;

import java.util.Map;

public final class BreakthroughScrollSupport {
    private static final int LIMIT_BREAK_SCROLL_PREFIX = 26140; // itemId / 100
    private static final int ADD_LIMIT_BREAK_SCROLL = 2614082;
    private static final long EQUIP_LIMIT_BREAK_CAP = 5_000_000L; // 197 ServerConfig.CHANNEL_PLAYER_LIMITBREAK

    private BreakthroughScrollSupport() {}

    /** 是否高版本武器突破石（体系A）。26308xx 是体系C角色破功石，不在此列。 */
    public static boolean isBreakthroughScroll(int itemId) {
        return itemId / 100 == LIMIT_BREAK_SCROLL_PREFIX;
    }

    public static boolean isAddLimitBreakScroll(int itemId) {
        return itemId == ADD_LIMIT_BREAK_SCROLL;
    }

    /**
     * 增量 incALB：优先走 WZ（197 原生 getItemProperty("info/incALB")）。
     * s9 的 getEquipStats 把 incALB 解析成 key "ALB"（ItemInformationProvider.java:675-676 substring(3)）。
     */
    private static long incALB(int itemId) {
        Map<String, Integer> stats = ItemInformationProvider.getInstance().getEquipStats(itemId);
        if (stats != null && stats.containsKey("ALB") && stats.get("ALB") != null && stats.get("ALB") > 0)
            return stats.get("ALB").longValue();
        return fallbackIncALB(itemId);
    }

    /** 本端 WZ 缺失时的 197 实测兜底（server197/wz/Item.wz/Consume/0261.img.xml）。 */
    private static long fallbackIncALB(int itemId) {
        switch (itemId) {
            case 2614000: return 10_000L;
            case 2614001: return 100_000L;
            case 2614002: return 1_000_000L;
            default: return 0L;
        }
    }

    private static int fallbackSuccess(int itemId) {
        switch (itemId) {
            case 2614000:
            case 2614001:
            case 2614002:
            case 2614082: return 100;
            default: return 0;
        }
    }

    /** 从 WZ info/success 取成功率；本端无该节点时用 197 实测常量。 */
    private static int successRate(int itemId) {
        Map<String, Integer> stats = ItemInformationProvider.getInstance().getEquipStats(itemId);
        if (stats != null && stats.containsKey("success") && stats.get("success") > 0)
            return stats.get("success");
        return fallbackSuccess(itemId);
    }

    /**
     * 处理一次「拖突破石到武器」。由 ScrollHandler 在砸卷前置分支调用。
     * @return true 表示已处理（含成功/失败/前置拒绝），调用方不得再走普通砸卷逻辑。
     */
    public static boolean handle(Client c, short scrollSlot, Equip toScroll, Item scroll) {
        if (toScroll == null || scroll == null || !isBreakthroughScroll(scroll.getItemId()))
            return false;

        Character chr = c.getPlayer();
        int itemId = scroll.getItemId();

        // 197 ItemScrollHandler.java:182 / :2570 — 只能用于武器。
        if (!ItemConstants.isWeapon(toScroll.getItemId())) {
            chr.message("突破失败，突破伤害只能用于武器。");
            return true;
        }

        final boolean additive = isAddLimitBreakScroll(itemId);
        // 197 ItemScrollHandler.java:186-191 — 每角色/每武器一次。
        if (additive && toScroll.getAddLimitNum() >= 1) {
            chr.message("该武器已适用活动突破极限效果。");
            return true;
        }

        long inc = incALB(itemId);
        int success = successRate(itemId);
        // 普通突破石必须有 incALB；极限突破石 2614082 的 incALB=0（197 走账号 502739/point），此处允许。
        if ((!additive && inc <= 0) || success <= 0) {
            chr.message("该突破石尚未配置突破值，无法使用。");
            return true;
        }

        // 上限校验（197 :199 / :2565）：普通累加不可超过 500 万。
        if (!additive && toScroll.getLimitBreak() + inc > EQUIP_LIMIT_BREAK_CAP) {
            chr.message("突破失败，本次突破后已超过本服武器突破上限 " + EQUIP_LIMIT_BREAK_CAP + " 点。");
            return true;
        }

        // 197 MapleItemInformationProvider.java:2557 / :2609 — success 判定。
        final boolean ok = Randomizer.nextInt(100) <= success;
        if (ok) {
            if (additive) {
                // 极限突破石 incALB=0，增量取账号能量；s9 无该体系，取 100 亿封顶的等效值由 WZ incALB 决定。
                // 本端兜底：把 addLimitPoint 写为 500 万（与装备上限同量级），并置 addLimitNum=1 幂等。
                long point = inc > 0 ? inc : EQUIP_LIMIT_BREAK_CAP;
                toScroll.setAddLimitPoint(point);
                toScroll.setAddLimitNum(1);
            } else {
                toScroll.setLimitBreak(toScroll.getLimitBreak() + inc);
            }
        }

        // 197 ItemScrollHandler.java:392-411 — 成功失败都扣 1 个。
        InventoryManipulator.removeFromSlot(c, InventoryType.USE, scroll.getPosition(), (short) 1, false);

        // 装备变更 + 角色伤害上限同步（s9 Character.computeEffectiveDamageCap）。
        chr.equipChanged();

        // 专用结果包（对应 197 LIMITBREAK_EFFECT），客户端按此演出。
        c.sendPacket(PacketCreator.limitbreakEffect(chr.getId(), ok, itemId, scroll.getPosition(),
                (short) 0, additive ? toScroll.getAddLimitPoint() : toScroll.getLimitBreak(),
                ok ? (additive ? toScroll.getAddLimitPoint() : inc) : 0L, toScroll));

        // 背包刷新（扣石 + 装备属性变化）。
        java.util.List<org.gms.client.inventory.ModifyInventory> mods = new java.util.ArrayList<>();
        // 卷轴扣减由 removeFromSlot 内部统一下发（与 ScrollHandler 等既有 handler 一致），此处不重复造 mode。
        mods.add(new org.gms.client.inventory.ModifyInventory(3, toScroll));
        mods.add(new org.gms.client.inventory.ModifyInventory(0, toScroll));
        c.sendPacket(PacketCreator.modifyInventory(true, mods));

        return true;
    }
}
