/*
 * 精灵/怪物收藏请求处理器（197 TMS280 → s9 移植，CP 0x3760，服务端数据层 + 协议骨架）。
 *
 * 来源：197 FamiliarPacket.java(398) 仅作为「客户端要什么字段」的布局参考；
 *       本移植使用 s9 私有 opcode 段，不复用 197 opcode。197 原始 .java 文件本机未找到，
 *       字段布局以任务书给定的契约为准（见下）。
 *
 * <p><b>请求包（C→S，RecvOpcode.FAMILIAR_ACTION=0x3760）</b>：
 * <pre>
 *   int mode                     // 0=进入/下发列表；1=召唤切换；2=升级
 *   mode 1: int familiarId       // 实例 id；0=取消召唤
 *   mode 2: int familiarId       // 实例 id
 * </pre>
 *
 * <p><b>回包布局（S→C，供客户端 lead 解析）</b>：
 * <pre>
 * FAMILIAR_LIST (SendOpcode 0x3761)：
 *   int   count
 *   ×count {
 *     int    familiarId   // 精灵实例 id（197 MonsterFamiliar.id）
 *     string name         // 精灵昵称（OutPacket.writeString，长度前缀由 s9 包实现决定）
 *     byte   grade        // 品级 0-4
 *     byte   level        // 等级 1-5
 *     int    exp          // 当前经验
 *     int    skill        // 技能 id
 *     int    opt1         // 附加选项1
 *     int    opt2         // 附加选项2
 *     int    opt3         // 附加选项3
 *     byte   summon       // 0=未召唤 1=召唤中
 *   }
 *
 * FAMILIAR_RESULT (SendOpcode 0x3762)：
 *   int mode        // 回显请求的 mode（0/1/2）
 *   int code        // 0=成功；1=精灵不存在；2=等级已满；3=经验不足；4=材料不足
 *   int familiarId  // 成功的精灵 id；失败时原样回显
 * </pre>
 *
 * <p><b>诚实边界</b>：客户端尚未实现 UI/解析，本 handler 只保证「读 mode + 按契约回包」的骨架；
 * 真实联调前需 lead 确认 0x3760 载荷顺序，如偏差只改本类读取部分。升级的经验和材料公式均为重建占位。
 */
package org.gms.net.server.channel.handlers;

import org.gms.client.Character;
import org.gms.client.Client;
import org.gms.client.inventory.MonsterFamiliar;
import org.gms.net.AbstractPacketHandler;
import org.gms.net.opcodes.SendOpcode;
import org.gms.net.packet.InPacket;
import org.gms.net.packet.OutPacket;
import org.gms.net.packet.Packet;
import org.gms.service.FamiliarService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.List;

/** 精灵请求处理器：0=进入列表 / 1=召唤切换 / 2=升级。 */
public final class FamiliarHandler extends AbstractPacketHandler {
    private static final Logger log = LoggerFactory.getLogger(FamiliarHandler.class);

    // 模式常量（与 RecvOpcode.FAMILIAR_ACTION 载荷约定一致）
    private static final int MODE_ENTER = 0;
    private static final int MODE_SUMMON = 1;
    private static final int MODE_LEVEL_UP = 2;

    // 结果码（与 FAMILIAR_RESULT.code 一致）
    private static final int CODE_OK = 0;
    private static final int CODE_NOT_FOUND = 1;

    /**
     * 每次「升级」请求附加的经验（重建占位；197 FamiliarCard 喂养增长公式未拿到真值）。
     * 给 1 个满级阈值的经验，保证材料足够时一次请求即可升级，便于协议骨架联调。
     */
    private static final int EXP_GAIN_PER_REQUEST = MonsterFamiliar.BASE_EXP_PER_LEVEL * MonsterFamiliar.MAX_LEVEL;

    @Override
    public void handlePacket(InPacket p, Client c) {
        final Character chr = c == null ? null : c.getPlayer();
        if (chr == null || p.available() < 4) {
            return;
        }
        final int mode = p.readInt();
        log.debug("[精灵] 收到请求 chr={} cid={} mode={} avail={}",
                chr.getName(), chr.getId(), mode, p.available());
        try {
            switch (mode) {
                case MODE_ENTER -> handleEnter(c, chr);
                case MODE_SUMMON -> handleSummon(c, chr, p);
                case MODE_LEVEL_UP -> handleLevelUp(c, chr, p);
                default -> log.warn("[精灵] 未知 mode={} cid={}", mode, chr.getId());
            }
        } catch (Exception e) {
            // 异常也回一个 RESULT，便于客户端定位；不吞掉异常原文，记 ERROR 供排障。
            log.error("[精灵] 处理失败 cid={} mode={}", chr.getId(), mode, e);
            c.sendPacket(result(mode, CODE_NOT_FOUND, 0));
        }
    }

    /** mode 0：下发玩家精灵列表 + 成功回执（回执 mode=0，familiarId=0）。 */
    private static void handleEnter(Client c, Character chr) {
        c.sendPacket(listPacket(chr.getId()));
        c.sendPacket(result(MODE_ENTER, CODE_OK, 0));
        log.info("[精灵] 下发列表 cid={} count={}", chr.getId(), FamiliarService.getFamiliars(chr.getId()).size());
    }

    /** mode 1：读 int familiarId，0=取消召唤；否则互斥切换到目标精灵。 */
    private static void handleSummon(Client c, Character chr, InPacket p) {
        if (p.available() < 4) {
            c.sendPacket(result(MODE_SUMMON, CODE_NOT_FOUND, 0));
            return;
        }
        int familiarId = p.readInt();
        boolean ok;
        if (familiarId == 0) {
            FamiliarService.clearSummon(chr.getId());
            ok = true;
        } else {
            ok = FamiliarService.setSummon(chr.getId(), familiarId);
        }
        c.sendPacket(result(MODE_SUMMON, ok ? CODE_OK : CODE_NOT_FOUND, familiarId));
        c.sendPacket(listPacket(chr.getId())); // 召唤态变化后同步最新列表（summon 字节更新）
    }

    /** mode 2：读 int familiarId；先加经验（重建占位），再走 FamiliarService.levelUp 扣材料升级。 */
    private static void handleLevelUp(Client c, Character chr, InPacket p) {
        if (p.available() < 4) {
            c.sendPacket(result(MODE_LEVEL_UP, CODE_NOT_FOUND, 0));
            return;
        }
        int familiarId = p.readInt();
        MonsterFamiliar f = FamiliarService.findById(chr.getId(), familiarId);
        if (f == null) {
            c.sendPacket(result(MODE_LEVEL_UP, CODE_NOT_FOUND, familiarId));
            return;
        }
        f.addExp(EXP_GAIN_PER_REQUEST);
        // addExp 就地改的对象来自 getFamiliars 的不可修改视图中的同一引用，需写回缓存以保持一致。
        FamiliarService.touch(chr.getId());
        int code = FamiliarService.levelUp(c, familiarId);
        c.sendPacket(result(MODE_LEVEL_UP, code, familiarId));
        if (code == CODE_OK) {
            c.sendPacket(listPacket(chr.getId())); // 升级后同步最新等级/经验
        }
    }

    // ========================================================================
    // 封包构造（字段布局见类注释，严格按契约顺序写）
    // ========================================================================

    /** FAMILIAR_LIST：int count + ×{...}。 */
    private static Packet listPacket(int characterId) {
        OutPacket p = OutPacket.create(SendOpcode.FAMILIAR_LIST);
        List<MonsterFamiliar> list = FamiliarService.getFamiliars(characterId);
        p.writeInt(list.size());
        for (MonsterFamiliar f : list) {
            p.writeInt(f.getId());
            p.writeString(f.getName());
            p.writeByte(f.getGrade());
            p.writeByte(f.getLevel());
            p.writeInt(f.getExp());
            p.writeInt(f.getSkill());
            p.writeInt(f.getOption1());
            p.writeInt(f.getOption2());
            p.writeInt(f.getOption3());
            p.writeByte(f.getSummon());
        }
        return p;
    }

    /** FAMILIAR_RESULT：int mode + int code + int familiarId。 */
    private static Packet result(int mode, int code, int familiarId) {
        OutPacket p = OutPacket.create(SendOpcode.FAMILIAR_RESULT);
        p.writeInt(mode);
        p.writeInt(code);
        p.writeInt(familiarId);
        return p;
    }
}
