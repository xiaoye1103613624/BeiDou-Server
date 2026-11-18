/*
	This file is part of the OdinMS Maple Story Server
    Copyright (C) 2008 Patrick Huy <patrick.huy@frz.cc>
		       Matthias Butz <matze@odinms.de>
		       Jan Christian Meyer <vimes@odinms.de>

    This program is free software: you can redistribute it and/or modify
    it under the terms of the GNU Affero General Public License as
    published by the Free Software Foundation version 3 as published by
    the Free Software Foundation. You may not use, modify or distribute
    this program under any other version of the GNU Affero General Public
    License.

    This program is distributed in the hope that it will be useful,
    but WITHOUT ANY WARRANTY; without even the implied warranty of
    MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
    GNU Affero General Public License for more details.

    You should have received a copy of the GNU Affero General Public License
    along with this program.  If not, see <http://www.gnu.org/licenses/>.
 */
package org.gms.net.server.channel.handlers;

import org.gms.client.Character;
import org.gms.client.Client;
import org.gms.net.AbstractPacketHandler;
import org.gms.net.packet.InPacket;
import org.gms.net.server.Server;
import org.gms.util.DatabaseConnection;
import org.gms.util.PacketCreator;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Instant;

/*
 *
 * @author BubblesDev
 */
public final class ReportHandler extends AbstractPacketHandler {
    public final void handlePacket(InPacket p, Client c) {
        int type = p.readByte(); //00 = Illegal program claim, 01 = Conversation claim
        String victim = p.readString();
        int reason = p.readByte();
        String description = sanitize(p.readString());
        if (type == 0) {
            if (c.getPlayer().getPossibleReports() > 0) {
                if (c.getPlayer().getMeso() > 299) {
                    c.getPlayer().decreaseReports();
                    c.getPlayer().gainMeso(-300, true);
                } else {
                    c.sendPacket(PacketCreator.reportResponse((byte) 4));
                    return;
                }
            } else {
                c.sendPacket(PacketCreator.reportResponse((byte) 2));
                return;
            }
            Server.getInstance().broadcastGMMessage(c.getWorld(), PacketCreator.serverNotice(6, victim + " was reported for: " + description));
            addReport(c.getPlayer().getId(), Character.getIdByName(victim), 0, description, "");
            c.sendPacket(PacketCreator.reportResponse((byte) 0)); // 成功也回执（0=成功）
        } else if (type == 1) {
            String chatlog = p.readString();
            if (chatlog == null) {
                chatlog = ""; // InPacket.readString 返回空串而非 null；保留兜底
            }
            if (c.getPlayer().getPossibleReports() > 0) {
                if (c.getPlayer().getMeso() > 299) {
                    c.getPlayer().decreaseReports();
                    c.getPlayer().gainMeso(-300, true);
                } else {
                    c.sendPacket(PacketCreator.reportResponse((byte) 4));
                    return;
                }
            } else {
                // 对齐 type==0：次数用尽应拒绝并回执，避免穿透写库
                c.sendPacket(PacketCreator.reportResponse((byte) 2));
                return;
            }
            Server.getInstance().broadcastGMMessage(c.getWorld(), PacketCreator.serverNotice(6, victim + " was reported for: " + description));
            addReport(c.getPlayer().getId(), Character.getIdByName(victim), reason, description, chatlog);
            c.sendPacket(PacketCreator.reportResponse((byte) 0)); // 成功回执
        } else {
            Server.getInstance().broadcastGMMessage(c.getWorld(), PacketCreator.serverNotice(6, c.getPlayer().getName() + " is probably packet editing. Got unknown report type, which is impossible."));
        }
    }

    /** 举报描述清洗：去掉换行/控制字符并限长，防止 GM 广播被注入刷屏。 */
    private static String sanitize(String s) {
        if (s == null) return "";
        String cleaned = s.replaceAll("[\\r\\n\\t\\x00-\\x1f]", " ").trim();
        return cleaned.length() > 200 ? cleaned.substring(0, 200) : cleaned;
    }

    private void addReport(int reporterid, int victimid, int reason, String description, String chatlog) {
        try (Connection con = DatabaseConnection.getConnection();
             PreparedStatement ps = con.prepareStatement("INSERT INTO reports (`reporttime`, `reporterid`, `victimid`, `reason`, `chatlog`, `description`) VALUES (?, ?, ?, ?, ?, ?)")) {
            ps.setTimestamp(1, Timestamp.from(Instant.now()));
            ps.setInt(2, reporterid);
            ps.setInt(3, victimid);
            ps.setInt(4, reason);
            ps.setString(5, chatlog);
            ps.setString(6, description);
            ps.executeUpdate();
        } catch (SQLException ex) {
            ex.printStackTrace();
        }
    }
}
