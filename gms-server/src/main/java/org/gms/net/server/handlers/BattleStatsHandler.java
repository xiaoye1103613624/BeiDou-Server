/*
 * BattleStatsHandler — 192 原生「战斗统计 Battle Analysis」上行处理器（B2 服务端）
 *
 * 协议取证：192 IDA CBattleRecordMan::RequestOnCalc@0x62ee00
 *   C->S opcode 956 (0x3BC)：byte bOn + byte bIsNew + byte bClear +（bOn 时）short 时长秒；
 *   S->C opcode 956：1B m_bServerOnCalc（许可）；见 OnServerOnCalcRequestResult@0x628900。
 * 本端 opcode 为 int（Opcode.getValue() 返回 int），0x3BC 全库检索仅命中 ExpTable 数值，无协议冲突。
 * 原生语义：bClear 清运行时；bIsNew 新统计；bOn 开；否则关。服务端只在正常登录在地图内的角色许可开启。
 * 本 handler 不触碰 CUSTOM_PACKET(0x3713)/DPT_TRACKER(0x3714) 既有伤害榜通道。
 */
package org.gms.net.server.handlers;

import org.gms.client.Character;
import org.gms.client.Client;
import org.gms.net.PacketHandler;
import org.gms.net.packet.InPacket;
import org.gms.util.I18nUtil;
import org.gms.util.PacketCreator;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class BattleStatsHandler implements PacketHandler {
    private static final Logger log = LoggerFactory.getLogger(BattleStatsHandler.class);

    @Override
    public void handlePacket(InPacket p, Client c) {
        final Character chr = c.getPlayer();
        if (chr == null) {
            log.warn(I18nUtil.getLogMessage("BattleStats.warn.noplayer"));
            return;
        }

        // 原生包恒为 3B 标志；bOn 时多 2B 时长（秒）。少于 3B 直接拒绝，避免误读后续字节导致包错位。
        if (p.available() < 3) {
            log.warn(I18nUtil.getLogMessage("BattleStats.warn.badpacket"), chr.getName(), p.available());
            return;
        }
        final boolean on = p.readByte() != 0;
        final boolean isNew = p.readByte() != 0;
        final boolean clear = p.readByte() != 0;
        final int durationSec = on && p.available() >= 2 ? Short.toUnsignedInt(p.readShort()) : 0;

        // 剩余字节按原生契约不应存在；若存在则 drain 掉，避免半包残留影响后续包解析。
        if (p.available() > 0) {
            log.warn(I18nUtil.getLogMessage("BattleStats.warn.badpacket"), chr.getName(), p.available());
            p.skip(p.available());
        }

        boolean allowed = false;
        if (clear) {
            // bClear：仅清本角色 battleStats 运行时，不改 dpt 伤害榜。
            chr.battleStatsClear("packet-clear");
        } else if (on) {
            // 仅在角色已登录且在地图内时许可；与 192 原生「服务端拒绝则本地清 m_bOnCalc」对齐。
            allowed = chr.isLoggedInWorld() && chr.getMap() != null;
            if (allowed) {
                // 原生 bIsNew 表示重新起一段统计；未带时长时服务端用当前时间作起点。
                chr.battleStatsOpen(isNew, durationSec);
            }
        } else {
            chr.battleStatsClose(durationSec);
        }

        // 956 回包恒 1B 许可，禁止加 subtype（对齐 OnServerOnCalcRequestResult@0x628900）。
        chr.sendPacket(PacketCreator.battleStatsResult(allowed));
    }

    @Override
    public boolean validateState(Client c) {
        return true;
    }
}
