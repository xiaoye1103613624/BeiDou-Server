/*
    This file is part of a Maple Story Server and is redistributed under the
    licence below
    s9 port (2026-11-18): package org.gms.*.
*/
package org.gms.server.lamp;

import org.gms.client.Character;
import org.gms.net.opcodes.SendOpcode;
import org.gms.net.packet.OutPacket;
import org.gms.net.packet.Packet;

/**
 * LP_LampPreview (0x373F): put a lamp on the client's map, where the player stands.
 *
 * <pre>
 *   short  opcode   0x373F
 *   byte   mode     0 = place a lamp, 1 = clear every preview on this map
 *   byte   lamp     index into LampCatalog
 *   int    mapId
 *   int    x        world x
 *   int    y        world y
 * </pre>
 * Sixteen bytes including the opcode, fixed size in both modes.
 */
public final class LampPackets {

    private LampPackets() {
    }

    public static final int MODE_PLACE = 0;
    public static final int MODE_CLEAR = 1;

    public static Packet lampPreview(int mode, int lampId, int mapId, int x, int y) {
        OutPacket p = OutPacket.create(SendOpcode.LAMP_PREVIEW);
        p.writeByte(mode);
        p.writeByte(lampId);
        p.writeInt(mapId);
        p.writeInt(x);
        p.writeInt(y);
        return p;
    }

    /** Place a preview lamp at the character's current position. */
    public static void sendTo(Character chr, int lampId, int mapId, int x, int y) {
        if (chr == null || chr.getClient() == null) {
            return;
        }
        chr.sendPacket(lampPreview(MODE_PLACE, lampId, mapId, x, y));
    }

    /** Remove every preview lamp from the map this player is standing in. */
    public static void clear(Character chr) {
        if (chr == null || chr.getClient() == null) {
            return;
        }
        chr.sendPacket(lampPreview(MODE_CLEAR, 0, chr.getMapId(), 0, 0));
    }
}
