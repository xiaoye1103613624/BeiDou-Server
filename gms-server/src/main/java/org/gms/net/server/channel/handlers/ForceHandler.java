/*
 * 神秘之力 / 奥术之力请求处理器（197 TMS280 → s9 移植，CP 0x3780，服务端数据层 + 协议骨架）。
 *
 * 来源（197 只读参考，由任务书给定；本机未找到 197 源码/配置，未逐字复验）：
 *   - config/arcaneforce.properties（GBK，实测）：arc=10 / attribute=100 / admin.full=true
 *   - ArcaneForceConfigGroup.java:16-18：配置键 arc / attribute / admin.full
 *   - MapleUnionInfo.java 等：arcaneForce 字段（玩家属性）
 *   - 192 客户端 UIArcaneForce.img(ArcEquip) / UIAuthenticForce.img(AutEquip)：装备面板展示
 *     （UI 由另一个 agent 做，本类只保证按契约回包）
 *
 * <p><b>请求包（C→S，RecvOpcode.FORCE_ACTION=0x3780）</b>：
 * <pre>
 *   int mode        // 0=查询；1=升级神秘之力；2=升级奥术之力
 * </pre>
 *
 * <p><b>回包布局（S→C，供客户端 lead 解析；严格按此顺序写）</b>：
 * <pre>
 * FORCE_INFO (SendOpcode 0x3781)：
 *   int arcaneForce      // 神秘之力（197 arcaneForce；地图门槛值，不进伤害乘区）
 *   int authenticForce   // 奥术之力（197 authenticForce）
 *   int arcaneLevel      // 神秘之力等级（升级次数）
 *   int authenticLevel   // 奥术之力等级（升级次数）
 * </pre>
 *
 * <p><b>诚实边界</b>：客户端尚未实现 UI/解析，本 handler 只保证「读 mode + 按契约回包」的骨架；
 * 公式来自 197 极简配置（每级 +10 / +100，无成长曲线表）；数值为进程内缓存（非 DB、未挂
 * Character、重启丢失）；地图门槛校验未接；Force Atom 技能特效明确排除。真实联调前需 lead
 * 确认 0x3780 载荷顺序，如偏差只改本类读取部分。
 */
package org.gms.net.server.channel.handlers;

import org.gms.client.Character;
import org.gms.client.Client;
import org.gms.net.AbstractPacketHandler;
import org.gms.net.opcodes.SendOpcode;
import org.gms.net.packet.InPacket;
import org.gms.net.packet.OutPacket;
import org.gms.net.packet.Packet;
import org.gms.service.ArcaneForceService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** 神秘/奥术之力请求处理器：0=查询 / 1=升级神秘之力 / 2=升级奥术之力。 */
public final class ForceHandler extends AbstractPacketHandler {
    private static final Logger log = LoggerFactory.getLogger(ForceHandler.class);

    // 模式常量（与 RecvOpcode.FORCE_ACTION 载荷约定一致）
    private static final int MODE_QUERY = 0;
    private static final int MODE_LEVEL_ARCANE = 1;
    private static final int MODE_LEVEL_AUTHENTIC = 2;

    @Override
    public void handlePacket(InPacket p, Client c) {
        final Character chr = c == null ? null : c.getPlayer();
        if (chr == null || p.available() < 4) {
            return;
        }
        final int mode = p.readInt();
        final int cid = chr.getId();
        log.debug("[力量] 收到请求 cid={} mode={} avail={}", cid, mode, p.available());
        switch (mode) {
            case MODE_QUERY -> c.sendPacket(infoPacket(cid));
            case MODE_LEVEL_ARCANE -> {
                int v = ArcaneForceService.levelUpForce(cid, ArcaneForceService.TYPE_ARCANE);
                log.debug("[力量] 升级神秘之力 cid={} result={}", cid, v);
                c.sendPacket(infoPacket(cid));
            }
            case MODE_LEVEL_AUTHENTIC -> {
                int v = ArcaneForceService.levelUpForce(cid, ArcaneForceService.TYPE_AUTHENTIC);
                log.debug("[力量] 升级奥术之力 cid={} result={}", cid, v);
                c.sendPacket(infoPacket(cid));
            }
            default -> log.warn("[力量] 未知 mode={} cid={}", mode, cid);
        }
    }

    /** FORCE_INFO：int arcaneForce + int authenticForce + int arcaneLevel + int authenticLevel。 */
    private static Packet infoPacket(int cid) {
        OutPacket out = OutPacket.create(SendOpcode.FORCE_INFO);
        out.writeInt(ArcaneForceService.getArcaneForce(cid));
        out.writeInt(ArcaneForceService.getAuthenticForce(cid));
        out.writeInt(ArcaneForceService.getArcaneLevel(cid));
        out.writeInt(ArcaneForceService.getAuthenticLevel(cid));
        return out;
    }
}
