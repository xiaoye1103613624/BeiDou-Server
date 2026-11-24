package org.gms.server.weather;

import org.gms.client.Character;
import org.gms.net.opcodes.SendOpcode;
import org.gms.net.packet.OutPacket;
import org.gms.net.packet.Packet;
import org.gms.net.server.world.World;

/**
 * LP_WeatherElement (0x3742) — 天气系统 V2 P0。
 *
 * <pre>
 *   short opcode              0x3742
 *   short version             配置版本（每次保存 +1）
 *   short gameDate            MMdd，如 1123 = 11月23日（HUD 显示 MM月DD日）
 *   byte[N] elements          现象强度：0=无 1=轻 2=中 3=强
 * </pre>
 *
 * 定长 version(2)+gameDate(2)+N 字节。N=ELEMENT_COUNT。
 * 与 0x373D（12 字段锁定）和 0x3741（byte[9] 锁定）分离，避免动这两个包。
 */
public final class WeatherElementPackets {

    /** 现象种类顺序（wire 索引）。客户端 WeatherTypes.h Element 枚举须逐字一致。 */
    public static final int ELEMENT_COUNT = 16;
    public static final int IDX_FOG = 0;        // 雾/轻雾
    public static final int IDX_HAZE = 1;       // 霾/烟幕/浮尘
    public static final int IDX_SAND = 2;       // 扬沙/沙尘暴
    public static final int IDX_WIND = 3;       // 大风/飑
    public static final int IDX_TORNADO = 4;    // 龙卷/尘卷风
    public static final int IDX_HAIL = 5;       // 冰雹/霰/冰粒
    public static final int IDX_FROST = 6;      // 霜/雾凇/雨凇
    public static final int IDX_ICE = 7;        // 结冰/冰针
    public static final int IDX_SNOW_COVER = 8; // 积雪
    public static final int IDX_THUNDER = 9;    // 雷暴/闪电
    public static final int IDX_AURORA = 10;    // 极光
    public static final int IDX_RAIN = 11;      // 毛毛雨/阵雨强度补充
    public static final int IDX_SNOWFALL = 12;  // 阵雪/米雪强度补充
    public static final int IDX_DEW = 13;       // 露
    public static final int IDX_LIGHT = 14;     // 光线/神光
    public static final int IDX_RESERVED = 15;

    private WeatherElementPackets() {
    }

    /** MMdd：1123 = 11月23日。 */
    public static int gameDate(java.time.LocalDate date) {
        if (date == null) {
            date = java.time.LocalDate.now();
        }
        return date.getMonthValue() * 100 + date.getDayOfMonth();
    }

    public static Packet sync(int version, int gameDate, int[] elements) {
        OutPacket p = OutPacket.create(SendOpcode.WEATHER_ELEMENT);
        p.writeShort(version);
        p.writeShort(gameDate);
        for (int i = 0; i < ELEMENT_COUNT; i++) {
            int v = (elements != null && i < elements.length) ? elements[i] : 0;
            p.writeByte((byte) Math.max(0, Math.min(3, v)));
        }
        return p;
    }

    public static void sendTo(Character chr, int version, int gameDate, int[] elements) {
        if (chr == null || chr.getClient() == null) {
            return;
        }
        chr.sendPacket(sync(version, gameDate, elements));
    }

    public static void broadcast(World world, int version, int gameDate, int[] elements) {
        if (world == null) {
            return;
        }
        var storage = world.getPlayerStorage();
        if (storage == null) {
            return;
        }
        Packet packet = sync(version, gameDate, elements);
        for (Character chr : storage.getAllCharacters()) {
            try {
                if (chr != null && chr.isLoggedInWorld()) {
                    chr.sendPacket(packet);
                }
            } catch (Exception ignored) {
                // one unhappy client must not cost the rest of the world
            }
        }
    }
}
