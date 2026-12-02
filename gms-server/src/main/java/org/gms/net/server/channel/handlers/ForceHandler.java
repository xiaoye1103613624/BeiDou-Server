/*
 * 神秘之力 / 奥术之力请求处理器（197 TMS280 → s9 移植，CP 0x3780，服务端数据层 + 协议骨架）。
 *
 * 来源（197 只读参考，由任务书给定；本机未找到 197 源码/配置，未逐字复验）：
 *   - config/arcaneforce.properties（GBK，实测）：arc=10 / attribute=100 / admin.full=true
 *   - ArcaneForceConfigGroup.java:16-18：配置键 arc / attribute / admin.full
 *   - MapleUnionInfo.java 等：arcaneForce 字段（玩家属性）
 *   - 192 客户端 UIArcaneForce.img(ArcEquip) / UIAuthenticForce.img(AutEquip)：装备面板展示
 *     （UI 由另一个 agent 做，本类只保证按契约回包）
 *
 * <p><b>请求包（C→S，RecvOpcode.FORCE_ACTION=0x3780）—— 2026-12-02 装备级扩展</b>：
 * <pre>
 *   int mode        // 0=查询；1=ARC金币升级；2=AUT金币升级；3=神秘徽章查询；4..9=解锁槽1..6
 *                   // 10=ARC融合(src,dst)；11=ARC喂符文(itemId,count)；12=AUT融合；13=AUT喂符文
 *   【mode1/2 双载荷，按 available() 分流，零回归】
 *     旧端 4B：仅 mode（原角色级固定 +10/+100，完全保留）
 *     新端 12B：mode + int dst(装备槽bodypart) + int itemId(符文ID) → 装备级金币升级
 *   【mode10/12 融合】mode + int src(背包符文槽) + int dst(装备槽bodypart) = 12B
 *   【mode11/13 喂符文】mode + int itemId + int count = 12B
 * </pre>
 *
 * <p><b>回包布局（S→C，SendOpcode.FORCE_INFO=0x3781）</b>：
 * <pre>
 *   【前 6×int32 原样不变 = 24B，旧端兼容铁律】
 *     int arcaneForce / authenticForce / arcaneLevel / authenticLevel / mysticUnlockMask / mysticLevelGate
 *   【追加装备级摘要】
 *     int slotCount N
 *     N × { int slotBodypart, int itemId, int lv, int exp, long needMeso } = 24B/条
 *   总长 = 28 + 24*N。needMeso 用 int64：197 权威 tms282MesoCost 返回 long
 *     （PLAN 附录C :557/:573，1714000 满级附近约 37 亿 > int32 上限，必须用 long 防溢出）。
 *   客户端 ForceHandlers 按 available() 逐条守卫，不足 24B 丢弃该条；旧端只读前 24B 忽略追加字节。
 * </pre>
 *
 * <p><b>197 权威依据（PLAN-FULL-FORCE.md）</b>：
 * <ul>
 *   <li>action 语义：ItemScrollHandler.java:930-1056(AUT) / :1058-1188(ARC)；
 *       ClientPacket.java:313-316(629 ARC) / :317-320(630 AUT)。</li>
 *   <li>满级：ARC=20 / AUT=11（:947/:1019/:1200 附近）。</li>
 *   <li>费用/EXP：ArcaneForceConfig.getMesoCost 逐字移植 tms282MesoCost（附录C/EquipSymbol.java:64-84）；
 *       getGrowthCost 照 282 :36-39（sacred 9l²+20l / arcane l²+11）。</li>
 *   <li>回包 opcode：MaplePacketCreator.UpdateArcaneForce :5788-5797 / UpdateAuthenticForce :5799-5808
 *       （本端不新增 629/630/2202/2203 双栈，按 D1 拍板在私有 0x3780/0x3781 上扩载荷）。</li>
 * </ul>
 *
 * <p><b>2026-12-02 改造</b>：mode1/2 扩装备级 action + 服务端二次校验（符文号段/满级/金币/EXP，
 * 不信任客户端，仿 ArcaneForceService.unlockSlot 的 chr.getLevel() 校验）；新增 mode10-13；
 * infoPacket 追加装备级摘要；DBG 日志清理，关键动作改 info 上线日志。
 * 属性重算/库存同步走 force-srv-model 落盘的 Equip.recalcArcStat/recalcAutStat + chr.forceUpdateItem。
 */
package org.gms.net.server.channel.handlers;

import org.gms.client.Character;
import org.gms.client.Client;
import org.gms.client.inventory.Equip;
import org.gms.client.inventory.Inventory;
import org.gms.client.inventory.InventoryType;
import org.gms.client.inventory.Item;
import org.gms.client.inventory.manipulator.InventoryManipulator;
import org.gms.config.ArcaneForceConfig;
import org.gms.net.AbstractPacketHandler;
import org.gms.net.opcodes.SendOpcode;
import org.gms.net.packet.InPacket;
import org.gms.net.packet.OutPacket;
import org.gms.net.packet.Packet;
import org.gms.service.ArcaneForceService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.List;

/** 神秘/奥术之力请求处理器：0=查询 / 1=ARC升级 / 2=AUT升级 / 3=徽章查询 / 4..9=解锁 / 10..13=装备级 action。 */
public final class ForceHandler extends AbstractPacketHandler {
    private static final Logger log = LoggerFactory.getLogger(ForceHandler.class);

    // 模式常量（与 RecvOpcode.FORCE_ACTION 载荷约定一致）
    private static final int MODE_QUERY = 0;
    private static final int MODE_LEVEL_ARCANE = 1;
    private static final int MODE_LEVEL_AUTHENTIC = 2;
    private static final int MODE_MYSTIC_QUERY = 3;     // 查询神秘徽章解锁状态
    private static final int MODE_UNLOCK_SLOT1 = 4;     // 解锁槽1（4..9 → 槽1..6）
    // 2026-12-02 装备级 action（PLAN §5.2 :346）
    private static final int MODE_ARC_FUSE = 10;       // ARC 融合 src→dst（197 action0）
    private static final int MODE_ARC_FEED = 11;       // ARC 喂符文 itemId×count（197 action2）
    private static final int MODE_AUT_FUSE = 12;       // AUT 融合 src→dst（197 action0）
    private static final int MODE_AUT_FEED = 13;       // AUT 喂符文 itemId×count（197 action2）

    /** 197 装备槽 bodypart 范围：ARC -1600..-1605（6 槽）/ AUT -1700..-1703（4 槽）。 */
    private static final short ARC_SLOT_MIN = -1605, ARC_SLOT_MAX = -1600;
    private static final short AUT_SLOT_MIN = -1703, AUT_SLOT_MAX = -1700;

    /** 装备级 action 返回结果码（写进上线日志，便于复盘）。 */
    private static final int ACT_OK = 0;
    private static final int ACT_BAD_SLOT = 1;    // 槽位非法/非符文
    private static final int ACT_FULL_LEVEL = 2;  // 已满级
    private static final int ACT_LOW_MESO = 3;    // 金币不足
    private static final int ACT_LOW_EXP = 4;     // EXP 不足
    private static final int ACT_NO_SRC = 5;      // 源符文/喂料不存在

    @Override
    public void handlePacket(InPacket p, Client c) {
        final Character chr = c == null ? null : c.getPlayer();
        if (chr == null || p.available() < 4) {
            return;
        }
        final int mode = p.readInt();
        final int cid = chr.getId();
        int avail = p.available();
        log.info("[力量] 收到请求 cid={} mode={} avail={}", cid, mode, avail);
        switch (mode) {
            case MODE_QUERY -> c.sendPacket(infoPacket(cid, chr));
            case MODE_LEVEL_ARCANE -> {
                // 旧端 4B：原角色级 +10（零回归）；新端 12B：装备级金币升级
                if (avail >= 8) {
                    int dst = p.readInt();
                    int itemId = p.readInt();
                    int code = upgradeByMeso(chr, true, (short) dst, itemId);
                    log.info("[力量] ARC装备升级 cid={} dst={} itemId={} code={}", cid, dst, itemId, code);
                } else {
                    int v = ArcaneForceService.levelUpForce(cid, ArcaneForceService.TYPE_ARCANE);
                    log.info("[力量] 升级神秘之力(旧端兼容) cid={} result={}", cid, v);
                }
                c.sendPacket(infoPacket(cid, chr));
            }
            case MODE_LEVEL_AUTHENTIC -> {
                if (avail >= 8) {
                    int dst = p.readInt();
                    int itemId = p.readInt();
                    int code = upgradeByMeso(chr, false, (short) dst, itemId);
                    log.info("[力量] AUT装备升级 cid={} dst={} itemId={} code={}", cid, dst, itemId, code);
                } else {
                    int v = ArcaneForceService.levelUpForce(cid, ArcaneForceService.TYPE_AUTHENTIC);
                    log.info("[力量] 升级奥术之力(旧端兼容) cid={} result={}", cid, v);
                }
                c.sendPacket(infoPacket(cid, chr));
            }
            case MODE_MYSTIC_QUERY -> {
                // 查询即 load + 回包（解锁状态随 FORCE_INFO 下发，无需额外回包类型）
                ArcaneForceService.load(cid);
                c.sendPacket(infoPacket(cid, chr));
            }
            case MODE_ARC_FUSE, MODE_AUT_FUSE -> {
                if (avail >= 8) {
                    int src = p.readInt();
                    int dst = p.readInt();
                    boolean arcane = mode == MODE_ARC_FUSE;
                    int code = fuseRune(chr, arcane, (short) src, (short) dst);
                    log.info("[力量] {}融合 cid={} src={} dst={} code={}",
                            arcane ? "ARC" : "AUT", cid, src, dst, code);
                } else {
                    log.warn("[力量] 融合载荷不足 cid={} mode={} avail={}", cid, mode, avail);
                }
                c.sendPacket(infoPacket(cid, chr));
            }
            case MODE_ARC_FEED, MODE_AUT_FEED -> {
                if (avail >= 8) {
                    int itemId = p.readInt();
                    int count = p.readInt();
                    boolean arcane = mode == MODE_ARC_FEED;
                    int code = feedRunes(chr, arcane, itemId, count);
                    log.info("[力量] {}喂符文 cid={} itemId={} count={} code={}",
                            arcane ? "ARC" : "AUT", cid, itemId, count, code);
                } else {
                    log.warn("[力量] 喂符文载荷不足 cid={} mode={} avail={}", cid, mode, avail);
                }
                c.sendPacket(infoPacket(cid, chr));
            }
            default -> {
                if (mode >= MODE_UNLOCK_SLOT1 && mode < MODE_UNLOCK_SLOT1 + ArcaneForceService.MYSTIC_SLOT_COUNT) {
                    int slot = mode - MODE_UNLOCK_SLOT1 + 1; // 4→1 ... 9→6
                    // 服务端二次校验 200 级（不信任客户端）；Character.getLevel() 权威。
                    int code = ArcaneForceService.unlockSlot(cid, slot, chr.getLevel());
                    log.info("[神秘徽章] 解锁请求 cid={} slot={} level={} code={}",
                            cid, slot, chr.getLevel(), code);
                    c.sendPacket(infoPacket(cid, chr));
                } else {
                    log.warn("[力量] 未知 mode={} cid={}", mode, cid);
                }
            }
        }
    }

    // ========================================================================
    // 装备级 action（197 ItemScrollHandler.java:930-1188 语义，按 PLAN §1.5 逐 action）
    // 所有入口均做服务端二次校验，不信任客户端：符文号段 / 槽位 / 满级 / 金币 / EXP。
    // ========================================================================

    /**
     * 金币升级（197 action1：AUT :1002 / ARC :1129）。
     * 校验 dst 槽在该系统 bodypart 范围内且装备存在且为对应号段符文；满级拒绝；
     * 金币/EXP 均服务端权威判定。失败不改动任何状态。
     */
    private static int upgradeByMeso(Character chr, boolean arcane, short dst, int itemId) {
        Inventory equipped = chr.getInventory(InventoryType.EQUIPPED);
        if (equipped == null) {
            return ACT_BAD_SLOT;
        }
        Item item = equipped.getItem(dst);
        if (!(item instanceof Equip equip)) {
            return ACT_BAD_SLOT;
        }
        // 符文号段二次校验（不信任客户端 itemId）：197 ItemConstants.isArcaneForce:757 / isAuthenticForce:761
        if (!isRuneOfSystem(equip.getItemId(), arcane)) {
            return ACT_BAD_SLOT;
        }
        if (equip.getItemId() != itemId) {
            return ACT_BAD_SLOT; // 装备槽实际符文与客户端声明不符
        }
        int level = arcane ? equip.getArcLevel() : equip.getAutLevel();
        int maxLevel = arcane ? ArcaneForceConfig.ARC_MAX_LEVEL : ArcaneForceConfig.AUT_MAX_LEVEL;
        if (level >= maxLevel) {
            return ACT_FULL_LEVEL; // 197 :947/:1019 满级拒绝
        }
        int needExp = ArcaneForceConfig.getGrowthCost(equip.getItemId(), level);
        int curExp = arcane ? equip.getArcExp() : equip.getAutExp();
        if (curExp < needExp) {
            return ACT_LOW_EXP; // 197 :1019/:1120 EXP 门槛
        }
        long needMeso = ArcaneForceConfig.getMesoCost(equip.getItemId(), level);
        if (chr.getMeso() < needMeso) {
            return ACT_LOW_MESO; // 197 :1002/:1129 金币不足中止
        }
        int job = chr.getJob().getId();
        if (arcane) {
            equip.setArcLevel(level + 1);
            equip.setArcExp(curExp - needExp);
            equip.recalcArcStat(job);          // 197 Equip.java:1360-1397
        } else {
            equip.setAutLevel(level + 1);
            equip.setAutExp(curExp - needExp);
            equip.recalcAutStat(job);          // 197 Equip.java:1408-1434
        }
        chr.gainMeso(-needMeso, arcane);       // ARC show=true 不飘字差异照 197 :1129；AUT show=false :1002
        chr.forceUpdateItem(equip);            // 197 player.forceUpdateItem :1003/:1130
        log.info("[力量] 金币升级成功 cid={} arcane={} itemId={} lv={}->{} meso=-{}",
                chr.getId(), arcane, equip.getItemId(), level, level + 1, needMeso);
        return ACT_OK;
    }

    /**
     * 融合（197 action0：AUT :964 / ARC :1092）：取 EQUIP 栏 src 符文，喂给已装备的同 ID 符文。
     * src 是背包槽位（short），dst 是装备槽 bodypart。消耗 1 个 src 符文。
     */
    private static int fuseRune(Character chr, boolean arcane, short src, short dst) {
        Inventory equipInv = chr.getInventory(InventoryType.EQUIP);
        Inventory equipped = chr.getInventory(InventoryType.EQUIPPED);
        if (equipInv == null || equipped == null) {
            return ACT_BAD_SLOT;
        }
        Item srcItem = equipInv.getItem(src);
        if (!(srcItem instanceof Equip srcEquip) || !isRuneOfSystem(srcEquip.getItemId(), arcane)) {
            return ACT_NO_SRC;
        }
        Item dstItem = equipped.getItem(dst);
        if (!(dstItem instanceof Equip dstEquip) || !isRuneOfSystem(dstEquip.getItemId(), arcane)) {
            return ACT_BAD_SLOT;
        }
        if (dstEquip.getItemId() != srcEquip.getItemId()) {
            return ACT_BAD_SLOT; // 197 要求同 ID 才能融合
        }
        int maxLevel = arcane ? ArcaneForceConfig.ARC_MAX_LEVEL : ArcaneForceConfig.AUT_MAX_LEVEL;
        int level = arcane ? dstEquip.getArcLevel() : dstEquip.getAutLevel();
        if (level >= maxLevel) {
            return ACT_FULL_LEVEL; // 197 :947/:1019
        }
        // 197 :966/:1094：tolexp = Σ(getUplevelNeedExp(1..level-1)) + 当前 exp + 源符文 exp
        int tolexp = 0;
        for (int lv = 1; lv < level; lv++) {
            tolexp += ArcaneForceConfig.getGrowthCost(dstEquip.getItemId(), lv);
        }
        int srcExp = arcane ? srcEquip.getArcExp() : srcEquip.getAutExp();
        int newExp = tolexp + srcExp;
        int job = chr.getJob().getId();
        if (arcane) {
            dstEquip.setArcExp(newExp);
            dstEquip.recalcArcStat(job);
        } else {
            dstEquip.setAutExp(newExp);
            dstEquip.recalcAutStat(job);
        }
        InventoryManipulator.removeFromSlot(chr.getClient(), InventoryType.EQUIP, src, (short) 1, false, true); // 197 :964/:1092
        chr.forceUpdateItem(dstEquip);
        log.info("[力量] 融合成功 cid={} arcane={} itemId={} src={} dst={} exp+={}",
                chr.getId(), arcane, dstEquip.getItemId(), src, dst, srcExp);
        return ACT_OK;
    }

    /**
     * 批量喂符文（197 action2：AUT :1041 / ARC :1165）：遍历 EQUIP 栏同 ID 的 1 级符文，每个 +1 exp，
     * 封顶 maxExp，最多 count 个；消耗 N 个符文。喂给已装备的同 ID 未满级符文。
     */
    private static int feedRunes(Character chr, boolean arcane, int itemId, int count) {
        Inventory equipped = chr.getInventory(InventoryType.EQUIPPED);
        if (equipped == null || count <= 0) {
            return ACT_NO_SRC;
        }
        // 找已装备的同 ID 符文（197 遍历 -1703..-1700 / -1600..-1605）
        Equip target = null;
        short[] slots = arcane ? new short[]{ -1600, -1601, -1602, -1603, -1604, -1605 }
                               : new short[]{ -1700, -1701, -1702, -1703 };
        for (short slot : slots) {
            Item it = equipped.getItem(slot);
            if (it instanceof Equip e && e.getItemId() == itemId && isRuneOfSystem(itemId, arcane)) {
                int maxLevel = arcane ? ArcaneForceConfig.ARC_MAX_LEVEL : ArcaneForceConfig.AUT_MAX_LEVEL;
                int lv = arcane ? e.getArcLevel() : e.getAutLevel();
                if (lv < maxLevel) {
                    target = e;
                    break;
                }
            }
        }
        if (target == null) {
            return ACT_BAD_SLOT;
        }
        Inventory equipInv = chr.getInventory(InventoryType.EQUIP);
        if (equipInv == null) {
            return ACT_NO_SRC;
        }
        int maxLevel = arcane ? ArcaneForceConfig.ARC_MAX_LEVEL : ArcaneForceConfig.AUT_MAX_LEVEL;
        int level = arcane ? target.getArcLevel() : target.getAutLevel();
        int maxExp = ArcaneForceConfig.getGrowthCost(itemId, level);
        int fed = 0;
        int curExp = arcane ? target.getArcExp() : target.getAutExp();
        for (Item item : new ArrayList<>(equipInv.listById(itemId))) {
            if (fed >= count || curExp >= maxExp) {
                break;
            }
            if (!(item instanceof Equip feedEquip)) {
                continue;
            }
            int feedLv = arcane ? feedEquip.getArcLevel() : feedEquip.getAutLevel();
            if (feedLv == 1 && (arcane ? feedEquip.getArcExp() : feedEquip.getAutExp()) == 1) {
                curExp++;
                fed++;
                InventoryManipulator.removeFromSlot(chr.getClient(), InventoryType.EQUIP,
                        item.getPosition(), (short) 1, false, true); // 197 :1041/:1165
            }
        }
        if (fed == 0) {
            return ACT_NO_SRC;
        }
        int job = chr.getJob().getId();
        if (arcane) {
            target.setArcExp(curExp);
            target.recalcArcStat(job);
        } else {
            target.setAutExp(curExp);
            target.recalcAutStat(job);
        }
        chr.forceUpdateItem(target);
        log.info("[力量] 喂符文成功 cid={} arcane={} itemId={} fed={} exp={}",
                chr.getId(), arcane, itemId, fed, curExp);
        return ACT_OK;
    }

    /** 符文号段二次校验：ARC=1712xxx；AUT=1713xxx + 1714xxx（197 isAuthenticForce:761 不含1714，按 PLAN §7.3 补）。 */
    private static boolean isRuneOfSystem(int itemId, boolean arcane) {
        return arcane ? ArcaneForceConfig.isArcaneForce(itemId)
                      : ArcaneForceConfig.isAuthenticForce(itemId);
    }

    // ========================================================================
    // 回包
    // ========================================================================

    /**
     * FORCE_INFO：前 6 int（arcaneForce/authenticForce/arcaneLevel/authenticLevel/mysticUnlockMask/
     * mysticLevelGate）顺序不动 = 24B 旧端兼容；追加 int slotCount + N×装备摘要（24B/条）。
     * needMeso 用 long（PLAN 附录C :557，tms282MesoCost 返回 long，1714 满级超 int32 上限）。
     */
    private static Packet infoPacket(int cid, Character chr) {
        OutPacket out = OutPacket.create(SendOpcode.FORCE_INFO);
        // —— 旧 24B 原样（零回归）——
        out.writeInt(ArcaneForceService.getArcaneForce(cid));
        out.writeInt(ArcaneForceService.getAuthenticForce(cid));
        out.writeInt(ArcaneForceService.getArcaneLevel(cid));
        out.writeInt(ArcaneForceService.getAuthenticLevel(cid));
        out.writeInt(ArcaneForceService.getUnlockMask(cid));
        out.writeInt(ArcaneForceService.getLevelGate(cid));
        // —— 追加装备级摘要 ——
        List<Equip> runes = collectEquippedRunes(chr);
        out.writeInt(runes.size());
        for (Equip e : runes) {
            int lv = ArcaneForceConfig.isArcaneForce(e.getItemId()) ? e.getArcLevel() : e.getAutLevel();
            int exp = ArcaneForceConfig.isArcaneForce(e.getItemId()) ? e.getArcExp() : e.getAutExp();
            long needMeso = ArcaneForceConfig.getMesoCost(e.getItemId(), lv);
            out.writeInt(e.getPosition());   // slotBodypart（ARC -1600..-1605 / AUT -1700..-1703）
            out.writeInt(e.getItemId());     // itemId
            out.writeInt(lv);                // lv（int32，不用 short）
            out.writeInt(exp);               // exp
            out.writeLong(needMeso);         // needMeso（int64，197 权威 long）
        }
        return out;
    }

    /** 收集身上所有 ARC/AUT 符文装备（槽位顺序：ARC -1600..-1605 → AUT -1700..-1703），供回包摘要。 */
    private static List<Equip> collectEquippedRunes(Character chr) {
        List<Equip> result = new ArrayList<>();
        Inventory equipped = chr.getInventory(InventoryType.EQUIPPED);
        if (equipped == null) {
            return result;
        }
        short[] slots = { -1600, -1601, -1602, -1603, -1604, -1605,
                          -1700, -1701, -1702, -1703 };
        for (short slot : slots) {
            Item it = equipped.getItem(slot);
            if (!(it instanceof Equip e)) {
                continue;
            }
            int itemId = e.getItemId();
            if (ArcaneForceConfig.isArcaneForce(itemId) || ArcaneForceConfig.isAuthenticForce(itemId)) {
                result.add(e);
            }
        }
        return result;
    }
}
