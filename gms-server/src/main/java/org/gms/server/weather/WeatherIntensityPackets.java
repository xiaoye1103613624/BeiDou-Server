package org.gms.server.weather;

import org.gms.client.Character;
import org.gms.net.opcodes.SendOpcode;
import org.gms.net.packet.OutPacket;
import org.gms.net.packet.Packet;
import org.gms.net.server.world.World;

/**
 * LP_WeatherIntensity (0x3741)：9 个天空的强度档，独立于 0x373D（其 12 字段锁定）。
 *
 * <pre>
 *   short opcode              0x3741
 *   short version             配置版本（每次保存 +1），客户端据此忽略旧包
 *   byte[9] intensities       profile id 0..8 的强度档 0=轻 1=中 2=强
 * </pre>
 *
 * 14 字节定长，无字符串。客户端在收包后覆盖本地强度表；未收过包时用参考语义默认。
 */
public final class WeatherIntensityPackets {

    private WeatherIntensityPackets() {
    }

    public static Packet sync(int version, int[] intensities) {
        OutPacket p = OutPacket.create(SendOpcode.WEATHER_INTENSITY);
        p.writeShort(version);
        for (int i = 0; i < 9; i++) {
            int v = (intensities != null && i < intensities.length) ? intensities[i] : 1;
            p.writeByte((byte) Math.max(0, Math.min(2, v)));
        }
        return p;
    }

    /** 发给单个玩家（进图/登录时补一包）。 */
    public static void sendTo(Character chr, int version, int[] intensities) {
        if (chr == null || chr.getClient() == null) {
            return;
        }
        chr.sendPacket(sync(version, intensities));
    }

    /** 广播给全世界在线玩家（配置热更时）。 */
    public static void broadcast(World world, int version, int[] intensities) {
        if (world == null) {
            return;
        }
        var storage = world.getPlayerStorage();
        if (storage == null) {
            return;
        }
        Packet packet = sync(version, intensities);
        for (Character chr : storage.getAllCharacters()) {
            try {
                if (chr != null && chr.isLoggedInWorld()) {
                    chr.sendPacket(packet);
                }
            } catch (Exception ignored) {
                // one unhappy client must not cost the rest of the world its intensity
            }
        }
    }
}
