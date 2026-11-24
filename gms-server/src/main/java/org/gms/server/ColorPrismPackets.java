/*
 * ColorPrismPackets — ColorPrism tint sync (native port 2026-11-18), adapted to BeiDou-Server_s9.
 * Wire (S->C SendOpcode.WEAPON_TINT_SYNC 0x372F) matches reference weapontint.cpp exactly:
 *   RESP_SNAPSHOT=1     : byte count, count×{int key, short hue, byte chroma, byte bright}
 *   RESP_RESULT=2       : byte code, string message
 *   RESP_REMOTE_TABLE=3 : int charId, byte count, count×{int key, short hue, byte chroma, byte bright}
 * HUE is a SIGNED short (sign selects rotate vs absolute) — never mask to 0xFFFF.
 */
package org.gms.server;

import org.gms.client.Character;
import org.gms.net.opcodes.SendOpcode;
import org.gms.net.packet.OutPacket;
import org.gms.net.packet.Packet;

import java.util.Map;

public final class ColorPrismPackets {
    public static final byte RESP_SNAPSHOT = 1;
    public static final byte RESP_RESULT = 2;
    public static final byte RESP_REMOTE_TABLE = 3;

    public static final byte RESULT_OK = 1;
    public static final byte RESULT_NO_ITEM = 3;
    public static final byte RESULT_NOT_TINTED = 4;
    public static final byte RESULT_FAILED = 5;

    private static final int MAX_ENTRIES = 255;

    private ColorPrismPackets() {}

    /** Every non-identity tint this character owns (worn or not) — the prism window snapshot. */
    public static Packet snapshot(Character player) {
        return buildTable(RESP_SNAPSHOT, player.getId(), TintStore.get().snapshot(player.getId()));
    }

    /** A map-wide table telling onlookers what a character is wearing (for others' avatars). */
    public static Packet remoteTable(int charId) {
        return buildTable(RESP_REMOTE_TABLE, charId, TintStore.get().snapshot(charId));
    }

    private static Packet buildTable(byte resp, int charId, Map<Integer, TintStore.Tint> tints) {
        OutPacket p = OutPacket.create(SendOpcode.WEAPON_TINT_SYNC);
        p.writeByte(resp);
        if (resp == RESP_REMOTE_TABLE) p.writeInt(charId);
        int count = Math.min(tints.size(), MAX_ENTRIES);
        p.writeByte(count);
        int i = 0;
        for (Map.Entry<Integer, TintStore.Tint> e : tints.entrySet()) {
            if (i++ >= count) break;
            TintStore.Tint t = e.getValue();
            p.writeInt(e.getKey());
            p.writeShort(t.hue());
            p.writeByte(t.chroma());
            p.writeByte(t.bright());
        }
        return p;
    }

    public static Packet result(byte code, String message) {
        OutPacket p = OutPacket.create(SendOpcode.WEAPON_TINT_SYNC);
        p.writeByte(RESP_RESULT);
        p.writeByte(code);
        p.writeString(message == null ? "" : message);
        return p;
    }
}
