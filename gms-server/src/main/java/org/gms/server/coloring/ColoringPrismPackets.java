/*
 * ColoringPrismPackets — 七彩棱镜 S→C 封包（中文包，S→C opcode 0x184）。
 *
 * 包体逐字遵守实现指南 §3.3：
 *   byte respType
 *     0 OPEN      无 body。
 *     1 DYE_LIST  short count, count×{int itemId, int hueBits, int satBits, int lightBits}
 *     2 DYE_MERGE int charId, short count, count×{同上}
 * float 用 Float.floatToIntBits 写成 int（客户端按位还原，指南 §4.2）。
 * 近零 HSL 过滤（|h|<0.01 && |s|<0.001 && |l|<0.001）在编码侧执行。
 * count 上限 256（指南建议 cap ≤ 256）。
 */
package org.gms.server.coloring;

import org.gms.net.opcodes.SendOpcode;
import org.gms.net.packet.OutPacket;
import org.gms.net.packet.Packet;

import java.util.List;

public final class ColoringPrismPackets {
    // respType 常量（与客户端 ColoringPrismPackets.h 一致）
    public static final byte RESP_OPEN = 0;
    public static final byte RESP_DYE_LIST = 1;
    public static final byte RESP_DYE_MERGE = 2;

    private static final int MAX_ENTRIES = 256;

    private ColoringPrismPackets() {}

    /** 打开染色窗（NPC 选择「七彩棱镜」）。 */
    public static Packet open() {
        OutPacket p = OutPacket.create(SendOpcode.COLORING_PRISM);
        p.writeByte(RESP_OPEN);
        return p;
    }

    /** 替换本人染色列表（登录 / 确认 / 清除后）。 */
    public static Packet dyeList(int charId) {
        return build(RESP_DYE_LIST, charId,
                ColoringPrismStorage.get().loadByCharacter(charId));
    }

    /** 某角色的染色，给同图其他人合并预览。 */
    public static Packet dyeMerge(int charId) {
        return build(RESP_DYE_MERGE, charId,
                ColoringPrismStorage.get().loadByCharacter(charId));
    }

    /** 用显式条目集构造 DYE_MERGE（CONFIRM 后的 singleton 广播，指南 §3.5）。 */
    public static Packet dyeMerge(int charId, List<ColoringPrismDye> dyes) {
        return build(RESP_DYE_MERGE, charId, dyes);
    }

    private static Packet build(byte resp, int charId, List<ColoringPrismDye> dyes) {
        OutPacket p = OutPacket.create(SendOpcode.COLORING_PRISM);
        p.writeByte(resp);
        if (resp == RESP_DYE_MERGE) p.writeInt(charId);
        int count = 0;
        for (ColoringPrismDye d : dyes)
            if (!d.isNearZero() && count < MAX_ENTRIES) count++;
        p.writeShort((short) count);
        int written = 0;
        for (ColoringPrismDye d : dyes) {
            if (written >= count) break;
            if (d.isNearZero()) continue;
            p.writeInt(d.itemId());
            p.writeInt(Float.floatToIntBits(d.hue()));
            p.writeInt(Float.floatToIntBits(d.sat()));
            p.writeInt(Float.floatToIntBits(d.light()));
            written++;
        }
        return p;
    }
}
