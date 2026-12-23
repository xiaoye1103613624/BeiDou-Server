package org.gms.net.server.channel.handlers;

import org.gms.client.Character;
import org.gms.client.Client;
import org.gms.net.AbstractPacketHandler;
import org.gms.net.opcodes.SendOpcode;
import org.gms.net.packet.InPacket;
import org.gms.net.packet.OutPacket;
import org.gms.server.quest.Quest;

/** 游戏助手任务详情：按 questId 返回接取/交付 NPC 与可操作状态（2026-12-21）。 */
public final class GameQuestInfoHandler extends AbstractPacketHandler {
    @Override
    public void handlePacket(InPacket p, Client c) {
        Character chr = c.getPlayer();
        if (chr == null) return;
        int questId = p.readInt();
        Quest q = Quest.getInstance(questId);
        int startNpc = q == null ? 0 : q.getNpcRequirement(false);
        int endNpc = q == null ? 0 : q.getNpcRequirement(true);
        boolean canStart = q != null && q.canStart(chr, startNpc);
        boolean canComplete = q != null && q.canComplete(chr, endNpc);

        OutPacket out = OutPacket.create(SendOpcode.GAME_QUEST_INFO);
        out.writeInt(questId);
        out.writeInt(startNpc);
        out.writeInt(endNpc);
        out.writeByte((byte) (canStart ? 1 : 0));
        out.writeByte((byte) (canComplete ? 1 : 0));
        c.sendPacket(out);
    }
}
