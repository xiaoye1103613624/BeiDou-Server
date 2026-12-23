package org.gms.net.server.channel.handlers;

import lombok.AllArgsConstructor;
import org.gms.client.Character;
import org.gms.client.Client;
import org.gms.dao.entity.GameNoticeDO;
import org.gms.manager.ServerManager;
import org.gms.net.AbstractPacketHandler;
import org.gms.net.opcodes.SendOpcode;
import org.gms.net.packet.InPacket;
import org.gms.net.packet.OutPacket;
import org.gms.service.GameNoticeService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.List;

/**
 * 游戏助手公告 C→S handler（2026-12-20）。
 * wire：C→S GAME_NOTICE_ACTION 0x37A6 = int mode(1列表/2详情) + [mode1: int limit | mode2: int id]
 *       S→C GAME_NOTICE_LIST 0x37A6 = short count + ×{int id, string title, string publishDate}
 *       S→C GAME_NOTICE_DETAIL 0x37A7 = int id + string title + string content
 */
@AllArgsConstructor
public final class GameNoticeHandler extends AbstractPacketHandler {
    private static final Logger log = LoggerFactory.getLogger(GameNoticeHandler.class);

    private final GameNoticeService gameNoticeService;

    public GameNoticeHandler() {
        this(ServerManager.getApplicationContext().getBean(GameNoticeService.class));
    }

    @Override
    public void handlePacket(InPacket p, Client c) {
        Character self = c.getPlayer();
        if (self == null) return;
        int mode = p.readInt();
        if (mode == 1) {
            int limit = p.readInt();
            List<GameNoticeDO> notices = gameNoticeService.recent(limit);
            OutPacket out = OutPacket.create(SendOpcode.GAME_NOTICE_LIST);
            out.writeShort(Math.min(300, notices.size()));
            for (GameNoticeDO n : notices) {
                out.writeInt(n.getId() == null ? 0 : n.getId().intValue());
                out.writeString(n.getTitle() == null ? "" : n.getTitle());
                out.writeString(n.getPublishTime() == null ? "" : new java.text.SimpleDateFormat("yyyy-MM-dd").format(n.getPublishTime()));
            }
            c.sendPacket(out);
        } else if (mode == 2) {
            int id = p.readInt();
            GameNoticeDO n = gameNoticeService.getById(id);
            OutPacket out = OutPacket.create(SendOpcode.GAME_NOTICE_DETAIL);
            out.writeInt(id);
            out.writeString(n == null || n.getTitle() == null ? "" : n.getTitle());
            out.writeString(n == null || n.getContent() == null ? "" : n.getContent());
            c.sendPacket(out);
        }
    }
}
