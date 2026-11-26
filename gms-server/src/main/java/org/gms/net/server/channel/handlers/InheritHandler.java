/*
 * 装备继承（传承卷轴 2538000）处理器 —— 方案A，服务端闭环，2026-11-26。
 *
 * <p><b>197 权威逻辑（已取证，严格照搬；只读参考，未改动 197 源码）</b>：
 * <ul>
 *   <li>ItemScrollHandler.java:546-550 mode==2：slea.readInt() tick → readShort src →
 *       readShort dec → inheritEquip(chr, src, dec)。</li>
 *   <li>ItemScrollHandler.java:579-597 inheritEquip：srcEquip = src 槽装备（可 EQUIPPED/EQUIP），
 *       decEquip = EQUIP 槽装备；调用 srcEquip.inherit(decEquip, srcEquip)；
 *       给幸存装备加不可交易 flag；背包删除 dec 槽装备；发 modifyInventory(true) +
 *       equipChanged()。即「dec 槽（属性来源）装备消失，src 槽幸存」。</li>
 *   <li>Equip.java:332-380 inherit：基础属性差值累加，其余字段按 197 顺序覆盖；
 *       s9 缺失字段按 nirvanaFlame 等已有容器映射，详见 Equip.inherit 的中文注释。</li>
 * </ul>
 *
 * <p><b>协议契约（客户端代理同步实现，严格一致）</b>：
 * <pre>
 * C→S RecvOpcode.INHERIT_ACTION = 0x3797 (14231)：
 *   int mode
 *   mode=0（开窗校验）：int scrollSlot
 *   mode=1（执行继承）：int scrollSlot, int srcSlot, int decSlot
 *
 * S→C SendOpcode.INHERIT_RESULT = 0x3798 (14232)：
 *   int mode, int code
 *   mode=0 查询回应：code 0=卷轴有效可开窗
 *   mode=1 执行结果：code 0=成功 / 1=无卷轴 / 2=无源装备 / 3=无目标装备 / 4=内部错误
 *   成功后另发 PacketCreator.modifyInventory(true, mods) 让客户端重建 src/dec/卷轴物品。
 * </pre>
 *
 * <p><b>诚实边界</b>：本实现仅完成服务端源码与编译验证，未做真机发包/客户端联调验包。
 */
package org.gms.net.server.channel.handlers;

import org.gms.client.Character;
import org.gms.client.Client;
import org.gms.client.inventory.Equip;
import org.gms.client.inventory.Inventory;
import org.gms.client.inventory.InventoryType;
import org.gms.client.inventory.Item;
import org.gms.client.inventory.ModifyInventory;
import org.gms.client.inventory.manipulator.InventoryManipulator;
import org.gms.constants.inventory.ItemConstants;
import org.gms.net.AbstractPacketHandler;
import org.gms.net.packet.InPacket;
import org.gms.util.PacketCreator;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.List;

/** 装备继承：开窗校验（mode 0）/ 执行继承（mode 1）。 */
public final class InheritHandler extends AbstractPacketHandler {
    private static final Logger log = LoggerFactory.getLogger(InheritHandler.class);

    private static final int MODE_CHECK = 0;
    private static final int MODE_EXECUTE = 1;

    /** code：0=成功 / 1=无卷轴 / 2=无源装备 / 3=无目标装备 / 4=内部错误。 */
    private static final int CODE_OK = 0;
    private static final int CODE_NO_SCROLL = 1;
    private static final int CODE_NO_SRC = 2;
    private static final int CODE_NO_DEC = 3;
    private static final int CODE_EXCEPTION = 4;

    /** 额外属性传承卷轴（方案A 拍板，2026-11-26）。 */
    private static final int INHERIT_SCROLL_ID = 2538000;

    /** ModifyInventory 操作码（与 InventoryManipulator.announceModifyInventory 一致）。 */
    private static final int MOD_GET_ITEM = 0;    // 新增/更新物品
    private static final int MOD_UPDATE_ITEM = 1; // 更新数量/属性
    private static final int MOD_REMOVE_ITEM = 3; // 删除物品

    @Override
    public void handlePacket(InPacket p, Client c) {
        final Character chr = c == null ? null : c.getPlayer();
        if (chr == null || p.available() < 4) {
            return;
        }
        final int mode = p.readInt();
        if (mode != MODE_CHECK && mode != MODE_EXECUTE) {
            log.warn("[装备继承] 未知 mode={} cid={}", mode, chr.getId());
            c.enableActions();
            return;
        }

        // 读序严格按契约：mode → scrollSlot →（mode=1 时）srcSlot, decSlot。
        if (p.available() < 4) {
            c.sendPacket(PacketCreator.inheritResult(mode, CODE_NO_SCROLL));
            c.enableActions();
            return;
        }
        final int scrollSlot = p.readInt();
        final int srcSlot = mode == MODE_EXECUTE && p.available() >= 4 ? p.readInt() : 0;
        final int decSlot = mode == MODE_EXECUTE && p.available() >= 4 ? p.readInt() : 0;

        if (!c.tryacquireClient()) {
            log.info("[装备继承] 客户端忙，丢弃 mode={} cid={}", mode, chr.getId());
            return;
        }
        try {
            if (mode == MODE_CHECK) {
                // mode0：仅校验卷轴存在（197 ItemScrollHandler.java:546-550 开窗入口语义）。
                final Inventory useInv = chr.getInventory(InventoryType.USE);
                final Item scroll = useInv.getItem((short) scrollSlot);
                final boolean valid = scroll != null && scroll.getItemId() == INHERIT_SCROLL_ID;
                c.sendPacket(PacketCreator.inheritResult(MODE_CHECK, valid ? CODE_OK : CODE_NO_SCROLL));
                return;
            }
            execute(c, chr, scrollSlot, srcSlot, decSlot);
        } finally {
            c.releaseClient();
            c.enableActions();
        }
    }

    /**
     * mode1：执行继承。照 197 ItemScrollHandler.java:579-597：
     * src 槽为幸存目标（可 EQUIPPED 负槽 / EQUIP 正槽），dec 槽为属性来源（固定 EQUIP 正槽），
     * dec 槽装备在成功后从背包删除。
     */
    private static void execute(Client c, Character chr, int scrollSlot, int srcSlot, int decSlot) {
        // 197 契约：scrollSlot 是 USE 栏槽位，固定校验道具 id。
        final Item scroll = chr.getInventory(InventoryType.USE).getItem((short) scrollSlot);
        if (scroll == null || scroll.getItemId() != INHERIT_SCROLL_ID) {
            c.sendPacket(PacketCreator.inheritResult(MODE_EXECUTE, CODE_NO_SCROLL));
            return;
        }

        // src：197 :581 按槽位正负选择 EQUIPPED/EQUIP；必须是 Equip。
        final InventoryType srcType = srcSlot < 0 ? InventoryType.EQUIPPED : InventoryType.EQUIP;
        final Item srcItem = chr.getInventory(srcType).getItem((short) srcSlot);
        if (!(srcItem instanceof Equip)) {
            c.sendPacket(PacketCreator.inheritResult(MODE_EXECUTE, CODE_NO_SRC));
            return;
        }
        // dec：197 :582 固定 EQUIP；必须是 Equip。
        final Item decItem = chr.getInventory(InventoryType.EQUIP).getItem((short) decSlot);
        if (!(decItem instanceof Equip)) {
            c.sendPacket(PacketCreator.inheritResult(MODE_EXECUTE, CODE_NO_DEC));
            return;
        }
        // 边界：src 与 dec 不能是同一件装备（不同栏位不可能同引用，这里额外保护同 itemId+slot 误配）。
        final Equip target = (Equip) srcItem;   // 幸存目标（197 srcEquip）
        final Equip source = (Equip) decItem;   // 属性来源（197 decEquip，将被删除）
        if (target == source
                || (srcSlot >= 0 && srcSlot == decSlot)) {
            c.sendPacket(PacketCreator.inheritResult(MODE_EXECUTE, CODE_NO_DEC));
            return;
        }

        try {
            // 继承前快照（197 调用 srcEquip.inherit(decEquip, srcEquip)：第二参数就是调用前 this）。
            final Equip targetBefore = (Equip) target.copy();
            // 卷轴扣减后的快照（ModifyInventory 需要发送「扣减后」的数量给客户端）。
            final Item scrollAfter = scroll.copy();
            scrollAfter.setQuantity((short) (scroll.getQuantity() - 1));

            target.inherit(source, targetBefore);

            // 197 ItemScrollHandler.java:586：幸存目标加不可交易 flag（UNTRADEABLE=0x08）。
            target.setFlag((short) (target.getFlag() | ItemConstants.UNTRADEABLE));

            // 197 :587-590：删来源装备（dec 槽）+ 扣卷轴；先构造 mods（构造时就读快照），
            // 再做实际背包删除，避免 removeItem 改掉 item 引用导致发包数量错误。
            final List<ModifyInventory> mods = new ArrayList<>();
            mods.add(new ModifyInventory(MOD_REMOVE_ITEM, source));        // 来源装备消失（dec 槽）
            mods.add(new ModifyInventory(MOD_UPDATE_ITEM, scrollAfter));   // 卷轴数量更新
            mods.add(new ModifyInventory(MOD_UPDATE_ITEM, target));        // 目标属性更新

            // 来源装备：197 chr.getInventory(EQUIP).removeItem(dec 槽)。
            final Inventory equipInv = chr.getInventory(InventoryType.EQUIP);
            equipInv.lockInventory();
            try {
                equipInv.removeItem((short) decSlot, (short) 1, false);
            } finally {
                equipInv.unlockInventory();
            }
            // 卷轴消耗 1 个（方案A：传承卷轴 2538000）。
            InventoryManipulator.removeById(c, InventoryType.USE, INHERIT_SCROLL_ID, 1, false, true);

            // 197 :592 modifyInventory(true) 让客户端重建 src/dec/卷轴物品。
            c.sendPacket(PacketCreator.modifyInventory(true, mods));

            // 197 :593 equipChanged()；s9 额外 forceUpdateItem + refreshCombatProfile（任务书要求）。
            chr.forceUpdateItem(target);
            chr.equipChanged();
            chr.refreshCombatProfile();

            log.info("[装备继承] 成功 player={} srcSlot={} srcItem={} decSlot={} decItem={} scrollSlot={}",
                    chr.getName(), srcSlot, target.getItemId(), decSlot, source.getItemId(), scrollSlot);
            c.sendPacket(PacketCreator.inheritResult(MODE_EXECUTE, CODE_OK));
        } catch (Exception e) {
            log.error("[装备继承] 执行失败 player={} srcSlot={} decSlot={} scrollSlot={}",
                    chr.getName(), srcSlot, decSlot, scrollSlot, e);
            c.sendPacket(PacketCreator.inheritResult(MODE_EXECUTE, CODE_EXCEPTION));
        }
    }
}
