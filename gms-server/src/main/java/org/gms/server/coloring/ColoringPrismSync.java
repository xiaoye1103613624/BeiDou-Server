/*
 * ColoringPrismSync — 七彩棱镜登录/进图同步（中文包，指南 §3.7）。
 *
 * 登录成功：给本人发 DYE_LIST（loadByCharacter）。
 * 玩家进入地图：
 *   broadcastToOthers(chr) — 我的染料 → 图上其他人（DYE_MERGE）。
 *   broadcastToNewer(chr)  — 图上其他人的染料 → 我（逐人 DYE_MERGE）。
 *
 * 刻意做成独立类：MapleMap / PlayerLoggedinHandler 只各加一行调用，
 * 不把染色逻辑摊进这两个核心文件（最小改动原则）。全部 best-effort，
 * 任何异常都吞掉，绝不让登录/进图因染色失败而中断。
 */
package org.gms.server.coloring;

import org.gms.client.Character;
import org.gms.net.packet.Packet;
import org.gms.server.maps.MapleMap;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class ColoringPrismSync {
    private static final Logger log = LoggerFactory.getLogger(ColoringPrismSync.class);

    private ColoringPrismSync() {}

    /** 登录成功后下发本人完整染色列表。 */
    public static void onLogin(Character chr) {
        try {
            chr.sendPacket(ColoringPrismPackets.dyeList(chr.getId()));
        } catch (Exception e) {
            log.warn("[ColoringPrism] onLogin failed char={}: {}", chr.getId(), e.getMessage());
        }
    }

    /** 进图：双向同步。由 MapleMap.addPlayer 末尾调用。 */
    public static void onEnterMap(Character chr) {
        try {
            broadcastMineToOthers(chr);
            broadcastOthersToMe(chr);
        } catch (Exception e) {
            log.warn("[ColoringPrism] onEnterMap failed char={}: {}", chr.getId(), e.getMessage());
        }
    }

    /** 我的染色 → 图上其他人（排除自己）。 */
    private static void broadcastMineToOthers(Character chr) {
        Packet merge = ColoringPrismPackets.dyeMerge(chr.getId());
        chr.getMap().broadcastMessage(chr, merge, false);
    }

    /** 图上其他人的染色 → 我（逐人发 DYE_MERGE(charId, ...)）。 */
    private static void broadcastOthersToMe(Character newer) {
        MapleMap map = newer.getMap();
        if (map == null) return;
        for (Character other : map.getCharacters()) {
            if (other == null || other.getId() == newer.getId()) continue;
            newer.sendPacket(ColoringPrismPackets.dyeMerge(other.getId()));
        }
    }
}
