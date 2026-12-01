/*
 * 公会技能请求处理器（197 TMS280 → s9 移植，CP 0x3790，服务端数据层 + 协议骨架）。
 *
 * 来源（197 只读参考，均已实读）：
 *   - handling/channel/handler/GuildHandler.java:469-482（REC_GUILD_SKLILL_PURCHASED）
 *       int skillId + byte level 增量；skill==null || id<91000000 拒绝；newLevel>skill.maxLevel 拒绝。
 *   - handling/world/guild/MapleGuild.java:214/219/486-500（guildskills DB 读写）
 *   - handling/world/guild/MapleGuild.java:1190-1195（getSkillLevel 未购买返回 0）
 *   - handling/world/guild/MapleGuild.java:1246-1269（purchaseSkill：等级/时长/广播）
 *   - tools/packet/GuildPacket.java:110-117（列表字段顺序：skillID/level/timestamp/purchaser/(activator)）
 *   - tools/packet/GuildPacket.java:160-173（购买广播字段顺序）
 *   - handling/opcode/GuildOpcode.java:29（REC_GUILD_SKLILL_PURCHASED=44）/ :66（GUILD_SKLILL_PURCHASED=160）
 *
 * <p><b>请求包（C→S，RecvOpcode.GUILD_SKILL_ACTION=0x3790）</b>：
 * <pre>
 *   int mode                       // 0=查询列表 / 1=购买技能 / 2=升级技能
 *   mode=1 购买：int skillId        // 197 GuildHandler.java:470 读 int skillId
 *   mode=2 升级：int skillId        // 197 GuildHandler.java:476 newLevel = 当前 + level(增量)
 * </pre>
 * 其余 mode 回 RESULT(code=1 权限不足) 并记 warn；未读满字段直接丢弃。
 *
 * <p><b>回包布局（S→C，供客户端 lead 解析；严格按此顺序写）</b>：
 * <pre>
 * GUILD_SKILL_LIST (SendOpcode 0x3791)：
 *   int   count
 *   ×count {
 *     int    skillId     // 技能 ID（>=91000000，197 skillID）
 *     int    level       // 技能等级（197 level，setByte 写入；此处按任务书用 int 下发）
 *     long   timestamp   // 到期时间戳（毫秒；-1=永久，197 period<=0 写 -1）
 *     string purchaser   // 购买者角色名（197 purchaser）
 *   }
 *
 * GUILD_SKILL_RESULT (SendOpcode 0x3792)：
 *   int mode     // 回显请求 mode（0/1/2）
 *   int code     // 0=成功 / 1=权限不足 / 2=积分不足 / 3=已满级
 *   int skillId  // 目标技能 id；查询成功时为 0
 * </pre>
 *
 * <p><b>诚实边界</b>：客户端 UI/解析由另一 agent 实现，本 handler 只保证「读 mode + 按契约回包」骨架；
 * 技能模板（KNOWN_SKILLS）为重建占位，缓存未接 DB，GP 消耗/公会等级/激活动作/公会广播均 TODO。
 * 联调前需 lead 确认 0x3790 载荷顺序与 0x3791/0x3792 字段宽度，如偏差只改本类读取/构造处。
 */
package org.gms.net.server.channel.handlers;

import org.gms.client.Character;
import org.gms.client.Client;
import org.gms.net.AbstractPacketHandler;
import org.gms.net.opcodes.SendOpcode;
import org.gms.net.packet.InPacket;
import org.gms.net.packet.OutPacket;
import org.gms.net.packet.Packet;
import org.gms.service.GuildSkillService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.List;

/** 公会技能请求处理器：查询0 / 购买1 / 升级2。 */
public final class GuildSkillHandler extends AbstractPacketHandler {
    private static final Logger log = LoggerFactory.getLogger(GuildSkillHandler.class);

    // 模式常量（s9 私有约定，见类注释；197 原协议无此 mode 字段，197 仅有购买 opcode 44）
    private static final int MODE_LIST = 0;
    private static final int MODE_BUY = 1;
    private static final int MODE_LEVEL_UP = 2;
    private static final int MODE_ACTIVATE = 3; // 2026-12-01：激活技能（197 MapleGuild.activateSkill）
    private static final int MODE_RESET = 4;    // 2026-12-01：重置技能（197 MapleGuild.resetSkill）

    @Override
    public void handlePacket(InPacket p, Client c) {
        final Character chr = c == null ? null : c.getPlayer();
        if (chr == null || p.available() < 4) {
            return;
        }
        final int mode = p.readInt();
        final int guildId = chr.getGuildId();
        log.debug("[公会技能] 收到请求 cid={} guildId={} mode={} avail={}",
                chr.getId(), guildId, mode, p.available());

        // 2026-12-01：权限对齐 197——只要求 guildId>0（GuildHandler.java:473），
        // 删除 s9 旧版 isGuildLeader 收紧（普通成员也可购买/升级，197 无会长硬门槛）。
        if (guildId <= 0) {
            c.sendPacket(result(mode, GuildSkillService.CODE_NO_PERMISSION, 0));
            return;
        }

        try {
            switch (mode) {
                case MODE_LIST -> {
                    // 查询列表：无额外载荷；197 列表随公会信息下发（GuildPacket.java:110-117），
                    // s9 改为独立 LIST opcode，客户端据 count 逐条读。
                    c.sendPacket(listPacket(guildId));
                }
                case MODE_BUY -> {
                    if (p.available() < 4) {
                        return;
                    }
                    int skillId = p.readInt();       // 197 GuildHandler.java:470 slea.readInt()
                    int code = GuildSkillService.purchaseSkill(guildId, skillId, chr.getName());
                    c.sendPacket(result(mode, code, skillId));
                    if (code == GuildSkillService.CODE_OK) {
                        GuildSkillService.flushToDb(guildId);
                        c.sendPacket(listPacket(guildId));
                    }
                }
                case MODE_LEVEL_UP -> {
                    if (p.available() < 4) {
                        return;
                    }
                    int skillId = p.readInt();       // 197 GuildHandler.java:470 skillId（升级复用购买包）
                    int code = GuildSkillService.levelUpSkill(guildId, skillId);
                    c.sendPacket(result(mode, code, skillId));
                    if (code == GuildSkillService.CODE_OK) {
                        GuildSkillService.flushToDb(guildId);
                        c.sendPacket(listPacket(guildId));
                    }
                }
                case MODE_ACTIVATE -> {
                    // 2026-12-01：激活技能（197 MapleGuild.java:1197-1210）。
                    if (p.available() < 4) return;
                    int skillId = p.readInt();
                    int code = GuildSkillService.activateSkill(guildId, skillId, chr.getName());
                    c.sendPacket(result(mode, code, skillId));
                    if (code == GuildSkillService.CODE_OK) {
                        GuildSkillService.flushToDb(guildId);
                        c.sendPacket(listPacket(guildId));
                    }
                }
                case MODE_RESET -> {
                    // 2026-12-01：重置技能（197 MapleGuild.java:1212-1228）——清空全部 + 扣 50000 GP。
                    // GP 是公会属性（Guild.getGP/gainGP），不是角色属性。
                    org.gms.net.server.guild.Guild guild = chr.getGuild();
                    int gp = guild == null ? 0 : guild.getGP();
                    int code = GuildSkillService.resetSkill(guildId, gp);
                    c.sendPacket(result(mode, code, 0));
                    if (code == GuildSkillService.CODE_OK) {
                        if (guild != null) guild.gainGP(-50000);
                        GuildSkillService.flushToDb(guildId);
                        c.sendPacket(listPacket(guildId));
                    }
                }
                default -> {
                    log.warn("[公会技能] 未知 mode={} cid={} guildId={}", mode, chr.getId(), guildId);
                    c.sendPacket(result(mode, GuildSkillService.CODE_NO_PERMISSION, 0));
                }
            }
        } catch (Exception e) {
            log.error("[公会技能] 处理失败 cid={} mode={}", chr.getId(), mode, e);
            c.sendPacket(result(mode, GuildSkillService.CODE_NO_PERMISSION, 0));
        }
    }

    // ========================================================================
    // 封包构造（字段布局见类注释，严格按契约顺序写）
    // ========================================================================

    /** GUILD_SKILL_LIST：int count + ×{int skillId, int level, long timestamp, string purchaser}。 */
    private static Packet listPacket(int guildId) {
        OutPacket out = OutPacket.create(SendOpcode.GUILD_SKILL_LIST);
        List<GuildSkillService.GuildSkillInfo> skills = GuildSkillService.getSkills(guildId);
        out.writeInt(skills.size());
        for (GuildSkillService.GuildSkillInfo info : skills) {
            out.writeInt(info.skillId());
            out.writeInt(info.level());
            out.writeLong(info.timestamp());
            out.writeString(info.purchaser());
        }
        return out;
    }

    /** GUILD_SKILL_RESULT：int mode + int code + int skillId。 */
    private static Packet result(int mode, int code, int skillId) {
        OutPacket out = OutPacket.create(SendOpcode.GUILD_SKILL_RESULT);
        out.writeInt(mode);
        out.writeInt(code);
        out.writeInt(skillId);
        return out;
    }
}
