/*
 * V 矩阵核心请求处理器（197 TMS280 → s9 移植，CP 0x3770，服务端数据层 + 协议骨架）。
 *
 * 来源（197 只读参考，均已实读）：
 *   - handling/channel/handler/PlayerHandler.java:5620-5764（装备/卸下/强化）
 *   - handling/channel/handler/PlayerHandler.java:5765-5777（分解）
 *   - handling/opcode/VCoreOpcode.java(45)：装备0/卸下1/移动2/强化4/分解5/批量分解6/
 *     制作7/栏位增强9/扩展栏位10/初始化11/锁定13/解锁14
 *   - tools/packet/VCoresPacket.java(127)：197 回包字段参考（本移植用 s9 私有 opcode，不复用）
 *
 * <p><b>请求包（C→S，RecvOpcode.VCORE_ACTION=0x3770）</b>：
 * <pre>
 *   int action                     // 197 VCoreOpcode 数值
 *   action=0 装备：int vcoreOid + int usedOid(-1=无) + int 保留 + int index(-1=自动)
 *   action=1 卸下：int vcoreOid + int 保留
 *   action=4 强化：int targetOid + int count + ×count{ int materialOid }
 *   action=5 分解：int vcoreOid
 *   其它 action：TODO（见 handle 内 switch，明确注释，不实现）
 * </pre>
 *
 * <p><b>回包布局（S→C，供客户端 lead 解析；严格按此顺序写）</b>：
 * <pre>
 * VCORE_LIST (SendOpcode 0x3771)：
 *   int   count
 *   ×count {
 *     int    vcoreid   // 核心 ID（实例/模板 id，197 vcoreid）
 *     byte   slot      // 位置状态：0=未装备 1=已装备 2=已激活
 *     byte   level     // 核心等级 0-25
 *     int    skill1    // 技能1 ID
 *     int    skill2    // 技能2 ID
 *     int    skill3    // 技能3 ID
 *     int    index     // V 矩阵栏位下标，-1=未放入
 *   }
 *
 * VCORE_RESULT (SendOpcode 0x3772)：
 *   int action   // 回显请求的 action
 *   int code     // 0=成功 1=核心不存在 2=状态不允许 3=栏位已满 4=材料不足 5=满级 6=配置不存在
 *   int vcoreid  // 成功/失败的目标核心 id；分解成功时回传产出碎片数（见 handler 注释）
 * </pre>
 *
 * <p><b>诚实边界</b>：客户端尚未实现 UI/解析，本 handler 只保证「读 action + 按契约回包」的骨架；
 * 强化经验阈值/分解产出为重建占位（见 VCoreService），碎片余额/核心缓存为进程内 ConcurrentHashMap
 * （重启丢失，未接 DB）。真实联调前需 lead 确认 0x3770 载荷顺序，如偏差只改本类读取部分。
 */
package org.gms.net.server.channel.handlers;

import org.gms.client.Character;
import org.gms.client.Client;
import org.gms.client.inventory.VCoreSkillEntry;
import org.gms.net.AbstractPacketHandler;
import org.gms.net.opcodes.SendOpcode;
import org.gms.net.packet.InPacket;
import org.gms.net.packet.OutPacket;
import org.gms.net.packet.Packet;
import org.gms.service.VCoreService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.List;

/** V 核心请求处理器：装备0 / 卸下1 / 强化4 / 分解5（其它模式 TODO）。 */
public final class VCoreHandler extends AbstractPacketHandler {
    private static final Logger log = LoggerFactory.getLogger(VCoreHandler.class);

    // 模式常量（197 VCoreOpcode，见类注释）
    private static final int ACTION_EQUIP = 0;
    private static final int ACTION_UNEQUIP = 1;
    private static final int ACTION_ENHANCE = 4;
    private static final int ACTION_DECOMPOSE = 5;
    /** action=3：查询核心列表（客户端打开 V 矩阵时主动拉取，服务端回 VCORE_LIST）。 */
    private static final int ACTION_LIST = 3;

    @Override
    public void handlePacket(InPacket p, Client c) {
        final Character chr = c == null ? null : c.getPlayer();
        if (chr == null || p.available() < 4) {
            return;
        }
        final int action = p.readInt();
        final int cid = chr.getId();
        log.debug("[V核心] 收到请求 cid={} action={} avail={}", cid, action, p.available());
        try {
            switch (action) {
                case ACTION_EQUIP -> handleEquip(c, cid, p);
                case ACTION_UNEQUIP -> handleUnequip(c, cid, p);
                case ACTION_ENHANCE -> handleEnhance(c, cid, p);
                case ACTION_DECOMPOSE -> handleDecompose(c, cid, p);
                case ACTION_LIST -> c.sendPacket(listPacket(cid));
                // TODO(明确的未实现模式，均来自 197 VCoreOpcode.java 第 9-18 行)：
                // case 2 移动核心：197 PlayerHandler 未在本任务指定的 5620-5760 段内实现；待补。
                // case 6 批量分解核心：197 PlayerHandler.java:5778-5795；待补（需批量读 oid + 累计碎片）。
                // case 7 制作核心：197 PlayerHandler.java:5796-5858；VCoreService.craft 已备好，
                //        待接 VCoreDataEntry 配置（职业/connectSkill/type）后开放。
                // case 9 栏位增强：197 PlayerHandler.java:5860-5881；VCoreService.enhanceSlot 已备好，
                //        待接矩阵点数扣除后开放。
                // case 10 扩展栏位 / case 11 初始化栏位：197 PlayerHandler.java:5883+；待补。
                // case 13 锁定核心 / case 14 解锁核心：197 VCoreSkillEntry.lock 字段已有，逻辑待补。
                default -> {
                    log.warn("[V核心] 未知/未实现 action={} cid={}（模式 2/6/7/9/10/11/13/14 为 TODO）", action, cid);
                    c.sendPacket(result(action, VCoreService.CODE_INVALID_STATE, 0));
                }
            }
        } catch (Exception e) {
            // 异常也回一个 RESULT，便于客户端定位；记 ERROR 保留原文供排障。
            log.error("[V核心] 处理失败 cid={} action={}", cid, action, e);
            c.sendPacket(result(action, VCoreService.CODE_NOT_FOUND, 0));
        }
    }

    /** action 0 装备：读 vcoreOid + usedOid + 保留 int + index。 */
    private static void handleEquip(Client c, int cid, InPacket p) {
        if (p.available() < 16) {
            c.sendPacket(result(ACTION_EQUIP, VCoreService.CODE_INVALID_STATE, 0));
            return;
        }
        int vcoreOid = p.readInt();          // 197 lea.readInt() @5632
        int usedOid = p.readInt();           // 197 usedvcoreoid @5633
        p.readInt();                         // 197 lea.readInt() @5634（保留/未知字段）
        int index = p.readInt();             // 197 index @5635
        int code = VCoreService.equip(cid, vcoreOid, usedOid, index);
        c.sendPacket(result(ACTION_EQUIP, code, vcoreOid));
        if (code == VCoreService.CODE_OK) {
            c.sendPacket(listPacket(cid));
        }
    }

    /** action 1 卸下：读 vcoreOid + 保留 int。 */
    private static void handleUnequip(Client c, int cid, InPacket p) {
        if (p.available() < 8) {
            c.sendPacket(result(ACTION_UNEQUIP, VCoreService.CODE_INVALID_STATE, 0));
            return;
        }
        int vcoreOid = p.readInt();          // 197 lea.readInt() @5689
        p.readInt();                         // 197 unk @5690（保留/未知字段）
        int code = VCoreService.unequip(cid, vcoreOid);
        c.sendPacket(result(ACTION_UNEQUIP, code, vcoreOid));
        if (code == VCoreService.CODE_OK) {
            c.sendPacket(listPacket(cid));
        }
    }

    /** action 4 强化：读 targetOid + count + ×count{ materialOid }。 */
    private static void handleEnhance(Client c, int cid, InPacket p) {
        if (p.available() < 8) {
            c.sendPacket(result(ACTION_ENHANCE, VCoreService.CODE_INVALID_STATE, 0));
            return;
        }
        int targetOid = p.readInt();         // 197 vcoreid @5716
        int count = p.readInt();             // 197 count @5717
        if (count < 0 || count > 100 || p.available() < count * 4) {
            // 防御：包体不足/异常数量直接拒绝，避免越界读。
            c.sendPacket(result(ACTION_ENHANCE, VCoreService.CODE_INVALID_STATE, targetOid));
            return;
        }
        List<Integer> materials = new ArrayList<>(count);
        for (int i = 0; i < count; i++) {
            materials.add(p.readInt());      // 197 vcoreid2 @5722
        }
        int code = VCoreService.enhance(cid, targetOid, materials);
        c.sendPacket(result(ACTION_ENHANCE, code, targetOid));
        if (code == VCoreService.CODE_OK) {
            c.sendPacket(listPacket(cid));
        }
    }

    /** action 5 分解：读 vcoreOid；成功后 VCORE_RESULT.vcoreid 回传产出碎片数。 */
    private static void handleDecompose(Client c, int cid, InPacket p) {
        if (p.available() < 4) {
            c.sendPacket(result(ACTION_DECOMPOSE, VCoreService.CODE_INVALID_STATE, 0));
            return;
        }
        int vcoreOid = p.readInt();          // 197 vcoreoid @5766
        int pieces = VCoreService.decompose(cid, vcoreOid);
        if (pieces < 0) {
            c.sendPacket(result(ACTION_DECOMPOSE, VCoreService.CODE_INVALID_STATE, vcoreOid));
            return;
        }
        // 197 第 5774-5775 行分别发 updateVCoreList(分解,-1) + addVCorePieceResult(pieces)；
        // s9 合并为：RESULT.vcoreid = 产出碎片数（客户端据此弹碎片提示，布局见类注释）。
        c.sendPacket(result(ACTION_DECOMPOSE, VCoreService.CODE_OK, pieces));
        c.sendPacket(listPacket(cid));
    }

    // ========================================================================
    // 封包构造（字段布局见类注释，严格按契约顺序写）
    // ========================================================================

    /** VCORE_LIST：int count + ×{int vcoreid, byte slot, byte level, int skill1/2/3, int index}。 */
    /** 构造 VCORE_LIST 封包（登录同步与 action=3 查询共用）。 */
    public static Packet listPacket(int characterId) {
        OutPacket out = OutPacket.create(SendOpcode.VCORE_LIST);
        List<VCoreSkillEntry> list = VCoreService.getCores(characterId);
        out.writeInt(list.size());
        for (VCoreSkillEntry e : list) {
            out.writeInt(e.getVcoreid());
            out.writeByte(e.getSlot());
            out.writeByte(e.getLevel());
            out.writeInt(e.getSkill1());
            out.writeInt(e.getSkill2());
            out.writeInt(e.getSkill3());
            out.writeInt(e.getIndex());
        }
        return out;
    }

    /** VCORE_RESULT：int action + int code + int vcoreid。 */
    private static Packet result(int action, int code, int vcoreid) {
        OutPacket out = OutPacket.create(SendOpcode.VCORE_RESULT);
        out.writeInt(action);
        out.writeInt(code);
        out.writeInt(vcoreid);
        return out;
    }
}
