/*
 * EnhanceHandler — 强化族通用 handler（UI_004 强化族移植，2026-11-21；14..20 真实逻辑 2026-11-22）。
 *
 * Wire 契约（自造协议，字段顺序见
 *   docs/features/ui004-enhancement-ui-port-2026-11/CONTRACT.md）：
 *   C→S 0x371D ENHANCE_ACTION : byte action, short cashSlot, int cashId,
 *                                short equipSlot, short matSlot, byte mode
 *   S→C 0x371E ENHANCE_RESULT : PacketCreator.sendEnhanceResult(...) 统一构造
 *
 * action 族 id（CONTRACT.md §族 id 表）：
 *   1..9  魔方族（红/黑/白金/附加/白附加/通用神奇/超级/六角/10 周年）
 *   10/11 金锤 / 白金锤（equip.setVicious +1、setUpgradeSlots +1）
 *   12/13 潜能印章 / 附加印章（<3 条时写下一个 potential 槽）
 *   14..20 石净化/炼金/协同/卷轴协同/罐/MasterPiece/Soul —— 真实逻辑见 applyStonePurify 等，
 *          概率/奖池/权重全部来自 EnhanceConfig7（社区/跨版本初值，非 CMS192 官方）。
 *
 * mode：0=执行，1=预览（不改装备，回包携带预览值），2=应用预览结果。
 * 概率与数值全部来自 EnhanceConfig / EnhanceConfig7（非 192 实测，可单点改）。
 * DB 持久化照抄 CashOperationHandler action 0x40 的 DB 全量回写模式
 * （ItemFactory.INVENTORY.saveItems 传全物品，否则其它物品会被删除）。
 *
 * 客户端同步要点：客户端 Equip 字段 private 且无 setter，ENHANCE_RESULT 里的数值仅作
 * UI 刷新/动画提示；改后装备数值必须通过 modifyInventory + forceUpdateItem（内部走
 * PacketCreator.addItemInfo，客户端 ItemParser.add_equip 重建 Equip）才能显示到 tooltip/装备栏。
 *
 * 14..20 背包类族的共同约定（CONTRACT-7 §同步与回包）：
 *   - 这些族多数不需要 equip；消耗/产出统一走 c.getAbstractPlayerInteraction().gainItem(id, ±qty, false)。
 *     已核实 gainItem 负数分支（AbstractPlayerInteraction.java:664-666）调用
 *     InventoryManipulator.removeById(..., true, false) → removeFromSlot → announceModifyInventory
 *     → c.sendPacket(modifyInventory(...))，即“背包增删由 gainItem 自身发包”，无需再手发包。
 *   - 执行成功后统一 persistInventory(chr, action) 做 DB 全量回写（无 equip 也要落库）。
 *   - 所有失败分支 result=0，先校验全部材料再动手，绝不消耗任何道具。
 */
package org.gms.net.server.channel.handlers;

import org.gms.client.Character;
import org.gms.client.Client;
import org.gms.client.inventory.Equip;
import org.gms.client.inventory.Inventory;
import org.gms.client.inventory.InventoryType;
import org.gms.client.inventory.Item;
import org.gms.client.inventory.ItemFactory;
import org.gms.client.inventory.ModifyInventory;
import org.gms.client.inventory.manipulator.InventoryManipulator;
import org.gms.constants.inventory.ItemConstants;
import org.gms.net.AbstractPacketHandler;
import org.gms.net.packet.InPacket;
import org.gms.server.ItemInformationProvider;
import org.gms.server.StatEffect;
import org.gms.util.DatabaseConnection;
import org.gms.util.PacketCreator;
import org.gms.util.Pair;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.sql.Connection;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 强化族通用请求 handler。
 *
 * <p>日志级别：入口/分支决策/成功里程碑/失败原因用 INFO；异常栈用 ERROR。
 * 本类不保留调试期 DBG 日志。</p>
 */
public final class EnhanceHandler extends AbstractPacketHandler {
    private static final Logger log = LoggerFactory.getLogger(EnhanceHandler.class);

    // -------------------------------------------------------------------------
    // action 族 id 常量（与 CONTRACT.md §族 id 表一一对应）。
    // -------------------------------------------------------------------------
    private static final byte CUBE_RED = 1;
    private static final byte CUBE_BLACK = 2;
    private static final byte CUBE_PLATINUM = 3;
    private static final byte CUBE_ADDITIONAL = 4;
    private static final byte CUBE_WHITE = 5;
    private static final byte CUBE_MIRACLE = 6;
    private static final byte CUBE_HYPER = 7;
    private static final byte CUBE_HEXA = 8;
    private static final byte CUBE_10TH = 9;
    private static final byte HAMMER_GOLD = 10;
    private static final byte HAMMER_WHITE = 11;
    private static final byte POTENTIAL_STAMP = 12;
    private static final byte ADDITIONAL_STAMP = 13;
    // 14..20 真实逻辑族（CONTRACT-7；配置在 EnhanceConfig7）。
    private static final byte STONE_PURIFY = 14;
    private static final byte JEWEL_CRAFT = 15;
    private static final byte SYNERGY = 16;
    private static final byte SCROLL_SYNERGY = 17;
    private static final byte ITEM_POT = 18;
    private static final byte MASTERPIECE = 19;
    private static final byte SOUL_COLLECTOR = 20;
    // 21 星之力强化（197 ItemScrollHandler.java:600-709 移植，2026-11-25）。
    // 复用 EnhanceActionPacket：cashId=星星道具(4001839)，matSlot=statMode(0普通/1抓星星/2防爆/3两者)。
    private static final byte STAR_FORCE = 21;
    // 22 涅槃火焰/火花（197 NirvanaFlame + nflame.properties 移植，2026-11-25）。
    // 复用 EnhanceActionPacket：cashId=火焰道具(5064501/5064502)，matSlot=品质上限(0=默认)。
    private static final byte FLAME = 22;

    // mode（CONTRACT.md §C→S 请求包）。
    private static final byte MODE_EXECUTE = 0;
    private static final byte MODE_PREVIEW = 1;
    private static final byte MODE_APPLY_PREVIEW = 2;

    // result 结果码（CONTRACT.md §S→C 回包）。
    private static final byte RESULT_FAIL = 0;
    private static final byte RESULT_SUCCESS = 1;

    // 概率/奖池/阈值全部走 EnhanceConfig7，禁止在此硬编码数值。

    /**
     * 预览暂存：mode=1 生成候选值后按角色+装备槽缓存，mode=2 应用时取出同一份，
     * 保证黑魔方/白附加的 Before→After 语义（预览与应用数值一致）。
     * key=chrId:equipSlot，value=最近一次预览快照；应用后移除。
     */
    private static final Map<String, EquipSnapshot> PREVIEW_CACHE = new ConcurrentHashMap<>();

    /** 共享随机源（14..20 族的奖池/概率抽取；魔方族沿用其局部 Random，互不干扰）。 */
    private static final Random RANDOM = new Random();

    @Override
    public void handlePacket(InPacket p, Client c) {
        final Character chr = c.getPlayer();
        if (chr == null || p.available() < 12) {
            // 包长不足（至少 1+2+4+2+2+1=12 字节）直接丢弃，避免半包读到野值。
            log.info("[Enhance] rejected: invalid packet or null player (available={})", p.available());
            c.enableActions();
            return;
        }

        // ---- 严格按 CONTRACT.md 顺序读 C→S 请求包 ----
        final byte action = p.readByte();
        final short cashSlot = p.readShort();
        final int cashId = p.readInt();
        final short equipSlot = p.readShort();
        final short matSlot = p.readShort();
        final byte mode = p.readByte();

        if (!c.tryacquireClient()) {
            // 客户端并发锁未拿到：不处理，避免重复消耗。
            log.info("[Enhance] rejected: client busy, action={} player={}", action & 0xFF, chr.getName());
            return;
        }

        try {
            // 预览模式（mode=1）不改装备、不消耗道具；其它模式统一走执行/应用。
            final boolean preview = (mode == MODE_PREVIEW);
            // 14..20 为背包类族：消耗/产出由各族方法自行精确处理（含无 equip 场景）。
            final boolean itemFamily = (action >= STONE_PURIFY && action <= SOUL_COLLECTOR);
            // 21 星之力：自身完成材料消耗/装备同步/Profile 刷新，需排除通用消耗与二次同步。
            final boolean starForceFamily = (action == STAR_FORCE);
            // 22 火焰：自身完成消耗/同步，排除通用消耗与二次同步。
            final boolean flameFamily = (action == FLAME);

            final Inventory equipInv = chr.getInventory(InventoryType.EQUIP);
            final Item equipItem = equipSlot != 0 ? equipInv.getItem(equipSlot) : null;
            final Equip equip = equipItem instanceof Equip ? (Equip) equipItem : null;

            // 魔方族、锤、印章需要有效装备；14..20 背包类族允许无装备。
            final boolean needsEquip = (action >= CUBE_RED && action <= ADDITIONAL_STAMP) || starForceFamily || flameFamily;
            if (needsEquip && equip == null) {
                log.info("[Enhance] reject action={} player={}: equip slot {} has no Equip",
                        action & 0xFF, chr.getName(), equipSlot);
                sendResult(c, action, RESULT_FAIL, equipSlot, emptySnapshot(), cashId);
                return;
            }

            log.info("[Enhance] entry action={} mode={} player={} cashSlot={} cashId={} equipSlot={} matSlot={}",
                    action & 0xFF, mode, chr.getName(), cashSlot, cashId, equipSlot, matSlot);

            // 预览值容器：mode=1 时用 preview 快照；mode=0/2 直接改 equip 后从 equip 读回。
            final EquipSnapshot snapshot = equip != null ? EquipSnapshot.of(equip) : new EquipSnapshot();
            byte result = RESULT_FAIL;

            if (action >= CUBE_RED && action <= CUBE_10TH) {
                // ---- 魔方族（1..9）----
                result = applyCube(action, equip, snapshot, mode, chr.getId(), equipSlot, cashId);
            } else if (action == HAMMER_GOLD || action == HAMMER_WHITE) {
                // ---- 金锤 / 白金锤（10/11）----
                result = applyHammer(action, equip, snapshot, mode, chr.getName());
            } else if (action == POTENTIAL_STAMP || action == ADDITIONAL_STAMP) {
                // ---- 潜能印章 / 附加印章（12/13）----
                result = applyStamp(action, equip, snapshot, mode);
            } else if (starForceFamily) {
                // ---- 21 星之力（197 ItemScrollHandler.java:600-709）：StarForceHandler 自带材料消耗 + 装备同步 ----
                // matSlot = statMode（0普通/1抓星星/2防爆/3两者）；equipSlot 目标装备。
                final org.gms.net.server.channel.handlers.StarForceHandler.Result sfResult =
                        org.gms.net.server.channel.handlers.StarForceHandler.apply(c, equip, matSlot);
                result = (sfResult == org.gms.net.server.channel.handlers.StarForceHandler.Result.SUCCESS)
                        ? RESULT_SUCCESS : RESULT_FAIL;
                // 星数已写入 equip，snapshot 读回最新值供回包（StarForceHandler 已 forceUpdateItem）。
                if (equip != null) {
                    snapshot.copyFrom(EquipSnapshot.of(equip));
                }
            } else if (flameFamily) {
                // ---- 22 涅槃火焰/火花（197 NirvanaFlame）：校验火焰道具→消耗→roll→同步 ----
                // cashId=火焰道具（5064501 黑涅槃 / 5064502 觉醒涅槃），matSlot=品质上限（0=默认9）。
                final int flameId = cashId;
                if (flameId != 5064501 && flameId != 5064502) {
                    log.info("[Enhance:22] flame reject: invalid flameId={} player={}", flameId, chr.getName());
                    result = RESULT_FAIL;
                } else if (chr.getItemQuantity(flameId, false) < 1) {
                    log.info("[Enhance:22] flame reject: no flame item={} player={}", flameId, chr.getName());
                    result = RESULT_FAIL;
                } else if (preview) {
                    result = RESULT_SUCCESS; // 预览：不消耗、不 roll
                } else {
                    consumeItem(c, chr, flameId, 1, FLAME);
                    // 品质上限：黑涅槃(5064501)=4（可决定是否应用），觉醒(5064502)=9（最高水准），
                    // 与 197 config/nflame.properties level.range.data 口径一致（此处取档位上限）。
                    int cap = (flameId == 5064502) ? 9 : 4;
                    if (matSlot > 0) cap = Math.min(cap, matSlot);
                    FlameRollHandler.roll(equip, cap);
                    // 装备同步 + Profile 重聚合（火焰的 boss/无视/总伤害来自 FlameStatProvider）。
                    c.sendPacket(PacketCreator.modifyInventory(true,
                            Collections.singletonList(new ModifyInventory(1, equip))));
                    chr.forceUpdateItem(equip);
                    chr.refreshCombatProfile();
                    snapshot.copyFrom(EquipSnapshot.of(equip));
                    result = RESULT_SUCCESS;
                    log.info("[Enhance:22] flame success player={} item={} equipId={} cap={}",
                            chr.getName(), flameId, equip.getItemId(), cap);
                }
            } else if (itemFamily) {
                // ---- 14..20 真实逻辑族：分发到 7 个私有方法 ----
                // 各族内部先校验全部材料，校验不通过直接 RESULT_FAIL 且不消耗。
                // preview 传入各族，保证预览不消耗、不产出。
                switch (action) {
                    case STONE_PURIFY:
                        result = applyStonePurify(c, chr, cashId, preview);
                        break;
                    case JEWEL_CRAFT:
                        result = applyJewelCraft(c, chr, cashId, matSlot, preview);
                        break;
                    case SYNERGY:
                        result = applySynergy(c, chr, cashId, matSlot, preview);
                        break;
                    case SCROLL_SYNERGY:
                        result = applyScrollSynergy(c, chr, cashId, preview);
                        break;
                    case ITEM_POT:
                        result = applyItemPot(c, chr, cashSlot, cashId, preview);
                        break;
                    case MASTERPIECE:
                        // 铁砧 = cashId，功能件 = equipSlot（equip），外形件 = matSlot（Equip）。
                        result = applyMasterpiece(c, chr, cashId, equip, matSlot, equipSlot, preview);
                        break;
                    case SOUL_COLLECTOR:
                        result = applySoulCollector(c, chr, cashId, equip, matSlot, preview);
                        break;
                    default:
                        // itemFamily 区间内理论可达不到，防御性处理。
                        log.warn("[Enhance] unhandled item family action={} player={}", action & 0xFF, chr.getName());
                        result = RESULT_FAIL;
                        break;
                }
            } else {
                log.info("[Enhance] reject: unknown action={} player={}", action & 0xFF, chr.getName());
                sendResult(c, action, RESULT_FAIL, equipSlot, snapshot, cashId);
                return;
            }

            // 预览模式不消耗、不持久化、不改装备；执行/应用预览成功后才消耗与落库。
            if (!preview && result == RESULT_SUCCESS) {
                if (!itemFamily && !starForceFamily && !flameFamily) {
                    // 魔方/锤/印章族：cashSlot>0 且 cashId 有效时，从 CASH 容器移除 1 个。
                    // 14..20 各族已在自己的方法内按真实材料精确消耗，此处必须跳过以免二次扣除。
                    // 21 星之力已在 StarForceHandler.apply 内扣星星，同样跳过。
                    consumeCashItem(c, chr, cashSlot, cashId, action);
                }

                // 客户端缓存同步（关键：客户端 Equip 字段 private 且无 setter，只能由
                // ItemParser.add_equip 重建对象）。仅当本次确实涉及 Equip（魔方族或铁砧/装魂族）
                // 时发送；纯背包族（14/15/16/17/18/20 碎片分支）由 gainItem 自带背包包刷新。
                // 21 星之力已在 StarForceHandler.apply 内做 modifyInventory+forceUpdateItem+refreshCombatProfile，跳过避免重复发包。
                if (equip != null && !starForceFamily && !flameFamily) {
                    c.sendPacket(PacketCreator.modifyInventory(true,
                            Collections.singletonList(new ModifyInventory(1, equip))));
                    chr.forceUpdateItem(equip);
                    // 强化改动了 Equip 的潜在/星之力/宝珠字段 → CombatStatProfile 缓存必须同步刷新，
                    // 否则伤害校验热点仍读旧 Profile（Character.java:286 的 volatile 快照，仅在
                    // reapplyLocalStats 刷新，forceUpdateItem 只发包不重算）。refreshCombatProfile
                    // 只重聚合 Profile、不动 local 属性，避免与本次强化上下文冲突。
                    chr.refreshCombatProfile();
                    log.info("[Enhance] standard equip sync sent action={} player={} equipSlot={} "
                            + "(modifyInventory + forceUpdateItem -> addItemInfo rebuild, profile refreshed)",
                            action & 0xFF, chr.getName(), equipSlot);
                }

                // DB 全量回写：ItemFactory.INVENTORY.saveItems 会先清空角色背包再重建，
                // 必须传所有背包物品，不能只传当前装备，否则其它物品会被删除。
                // 14..20 背包类族无 equip 也必须落库，故 persistInventory 对所有成功分支统一执行。
                persistInventory(chr, action);
            }

            // 统一回包：从 equip 读最新值（执行/应用）或用 snapshot（预览）。
            final EquipSnapshot out = (!preview && equip != null) ? EquipSnapshot.of(equip) : snapshot;
            sendResult(c, action, result, equipSlot, out, cashId);
            log.info("[Enhance] done action={} mode={} result={} player={} equipSlot={}",
                    action & 0xFF, mode, result, chr.getName(), equipSlot);
        } finally {
            c.releaseClient();
            c.enableActions();
        }
    }

    // =========================================================================
    // 14..20 真实逻辑族（CONTRACT-7；所有概率/池/阈值来自 EnhanceConfig7）
    // =========================================================================

    /**
     * 族 14 — 石净化 stonePurify（CONTRACT-7 §族 14）。
     * 输入：cashId=5060023 净化石（CASH 页持有）+ 混沌箱 PURIFY_BOX_ID（背包持有 ≥1）。
     * 校验：两种材料均 ≥1（先校验再动手）；任一不足 → WARN + RESULT_FAIL，不消耗。
     * 逻辑：消耗净化石×1 + 混沌箱×1 → 从 PURIFY_REWARDS 按权重随机 1 件 → gainItem。
     * 一手文本“获得一种”，必出 1 件，故材料足够时恒成功；是否抽到稀有档（PURIFY_RARE_IDS）
     * 仅用于日志语义（回包无独立字段携裁 isRare，客户端按背包刷新体现产出）。
     *
     * @param preview true=预览：只校验材料，不消耗不产出
     */
    private byte applyStonePurify(Client c, Character chr, int cashId, boolean preview) {
        final int stoneId = EnhanceConfig7.PURIFY_STONE_ID;
        final int boxId = EnhanceConfig7.PURIFY_BOX_ID;
        if (cashId != stoneId) {
            log.warn("[Enhance:14] purify reject: cashId={} != stoneId={} player={}", cashId, stoneId, chr.getName());
            return RESULT_FAIL;
        }
        final int stoneCount = chr.getItemQuantity(stoneId, false);
        final int boxCount = chr.getItemQuantity(boxId, false);
        if (stoneCount < 1 || boxCount < 1) {
            log.warn("[Enhance:14] purify reject: insufficient materials stone={} box={} player={}",
                    stoneCount, boxCount, chr.getName());
            return RESULT_FAIL;
        }
        if (preview) {
            return RESULT_SUCCESS;
        }
        // 先扣材料（两种都够，gainItem 负数自带 modifyInventory），再随机产出。
        consumeItem(c, chr, stoneId, 1, (byte) STONE_PURIFY);
        consumeItem(c, chr, boxId, 1, (byte) STONE_PURIFY);
        final int rewardId = rollByWeight(EnhanceConfig7.PURIFY_REWARDS);
        produceItem(c, rewardId, 1, (byte) STONE_PURIFY);
        log.info("[Enhance:14] purify success player={} reward={} rare={}",
                chr.getName(), rewardId, contains(EnhanceConfig7.PURIFY_RARE_IDS, rewardId));
        return RESULT_SUCCESS;
    }

    /**
     * 族 15 — 宝石炼金 jewelCraft（CONTRACT-7 §族 15）。
     * 输入：两枚同级宝石（cashId = 第一枚 itemId；matSlot = 第二枚所在槽，客户端未填时用同种数量兜底）。
     * 校验：JEWEL_ENABLED、cashId 属于 JEWEL_IDS、等级 < S（S 不可再合成）、同种 ≥2。
     * 逻辑：按 JEWEL_RATE[lv] 判定；成功消耗 2 产 1 个高一级；失败消耗 2 返 1 个原级。
     * 概率为社区整理值（C→B 70% / B→A 50% / A→S 30%），非 CMS192 官方。
     */
    private byte applyJewelCraft(Client c, Character chr, int cashId, short matSlot, boolean preview) {
        if (!EnhanceConfig7.JEWEL_ENABLED) {
            log.warn("[Enhance:15] jewel reject: disabled by config player={}", chr.getName());
            return RESULT_FAIL;
        }
        final Integer lv = EnhanceConfig7.JEWEL_LEVEL.get(cashId);
        if (lv == null) {
            log.warn("[Enhance:15] jewel reject: cashId={} not a jewel player={}", cashId, chr.getName());
            return RESULT_FAIL;
        }
        if (lv >= EnhanceConfig7.JEWEL_IDS.length - 1) {
            log.warn("[Enhance:15] jewel reject: top tier (S) cannot craft player={} itemId={}", chr.getName(), cashId);
            return RESULT_FAIL;
        }
        // 校验第二枚：优先 matSlot 指向的 USE/CASH 道具须为同种宝石；否则按同种数量兜底。
        if (!hasSecondMaterial(c, chr, matSlot, cashId, 2)) {
            log.warn("[Enhance:15] jewel reject: need 2 same jewels itemId={} player={}", cashId, chr.getName());
            return RESULT_FAIL;
        }
        if (preview) {
            return RESULT_SUCCESS;
        }
        consumeItem(c, chr, cashId, 2, (byte) JEWEL_CRAFT);
        final boolean success = RANDOM.nextDouble() < EnhanceConfig7.JEWEL_RATE[lv];
        final int resultId = success ? EnhanceConfig7.JEWEL_IDS[lv + 1] : cashId;
        produceItem(c, resultId, 1, (byte) JEWEL_CRAFT);
        log.info("[Enhance:15] jewel {} player={} from={} to={} rate={}",
                success ? "success" : "fail(refund)", chr.getName(), cashId, resultId,
                EnhanceConfig7.JEWEL_RATE[lv]);
        return RESULT_SUCCESS;
    }

    /**
     * 族 16 — 协同机 SynergyMachine（CONTRACT-7 §族 16）。
     * 输入：两件协同消耗品（cashId + matSlot 对应 itemId）属 SYNERGY_RECIPES；2→1，100% 成功，
     * 产物按配方池随机。2048402 默认关闭（SYNERGY_2048402_ENABLED=false）→ result=0 且不消耗。
     * 排除产物类不可再合成（SYNERGY_RESULT_IDS）。
     */
    private byte applySynergy(Client c, Character chr, int cashId, short matSlot, boolean preview) {
        final int[] pool = EnhanceConfig7.SYNERGY_RECIPES.get(cashId);
        if (pool == null || !contains(EnhanceConfig7.SYNERGY_INPUT_IDS, cashId)) {
            log.warn("[Enhance:16] synergy reject: cashId={} not a recipe input player={}", cashId, chr.getName());
            return RESULT_FAIL;
        }
        if (cashId == EnhanceConfig7.SYNERGY_2048402_ID && !EnhanceConfig7.SYNERGY_2048402_ENABLED) {
            log.warn("[Enhance:16] synergy reject: machine {} disabled by config player={}",
                    EnhanceConfig7.SYNERGY_2048402_ID, chr.getName());
            return RESULT_FAIL;
        }
        if (contains(EnhanceConfig7.SYNERGY_RESULT_IDS, cashId)) {
            log.warn("[Enhance:16] synergy reject: result item cannot be re-synthesized player={}", chr.getName());
            return RESULT_FAIL;
        }
        // 两件输入：同种机器道具需持有 ≥2（matSlot 为第二件槽位提示）。
        if (chr.getItemQuantity(cashId, false) < 2 || !hasSecondMaterial(c, chr, matSlot, cashId, 2)) {
            log.warn("[Enhance:16] synergy reject: need 2 of machine itemId={} player={}", cashId, chr.getName());
            return RESULT_FAIL;
        }
        if (preview) {
            return RESULT_SUCCESS;
        }
        consumeItem(c, chr, cashId, 2, (byte) SYNERGY);
        final int rewardId = pool[RANDOM.nextInt(pool.length)];
        produceItem(c, rewardId, 1, (byte) SYNERGY);
        log.info("[Enhance:16] synergy success player={} machine={} reward={}", chr.getName(), cashId, rewardId);
        return RESULT_SUCCESS;
    }

    /**
     * 族 17 — 卷轴协同 ScrollSynergyMachine（CONTRACT-7 §族 17）。
     * 输入：2 张 204 前缀卷轴（USE 页，itemId/100==SCROLL_SYNERGY_PREFIX，且非产物 SCROLL_SYNERGY_RESULT）。
     * 逻辑：消耗 2 → 产出 1 本神秘卷轴书（SCROLL_SYNERGY_RESULT 池随机，100%），产物 untradeable。
     * 产物需设置不可交易 flag，故用 InventoryManipulator.addFromDrop（同样自带 modifyInventory 发包），
     * 而非无法设置 flag 的 gainItem；删除仍统一用 gainItem 负数。
     * 注意：这是“卷轴合成”不是“砸卷”，砸卷走既有 ScrollEquip，不动。
     */
    private byte applyScrollSynergy(Client c, Character chr, int cashId, boolean preview) {
        if (!isScrollInput(cashId)) {
            log.warn("[Enhance:17] scroll synergy reject: cashId={} not a 204 scroll player={}", cashId, chr.getName());
            return RESULT_FAIL;
        }
        // 收集 USE 页所有符合条件的卷轴（含 cashId 本身），总量须 ≥2。
        final List<Item> scrolls = new ArrayList<>();
        for (Item it : chr.getInventory(InventoryType.USE).list()) {
            if (it != null && isScrollInput(it.getItemId())) {
                scrolls.add(it);
            }
        }
        int total = 0;
        for (Item it : scrolls) {
            total += it.getQuantity();
        }
        if (total < 2) {
            log.warn("[Enhance:17] scroll synergy reject: total 204 scrolls={} <2 player={}", total, chr.getName());
            return RESULT_FAIL;
        }
        if (preview) {
            return RESULT_SUCCESS;
        }
        // 先扣 2 张（可能跨槽/跨 itemId，按槽逐个扣，removeFromSlot 自带 modifyInventory）。
        int need = 2;
        for (Item it : scrolls) {
            if (need <= 0) break;
            final int take = Math.min(need, it.getQuantity());
            InventoryManipulator.removeFromSlot(c, InventoryType.USE, it.getPosition(), (short) take, false);
            need -= take;
        }
        log.info("[Enhance:17] scroll synergy consumed player={} scrolls=2 cashId={}", chr.getName(), cashId);
        final int[] pool = EnhanceConfig7.SCROLL_SYNERGY_RESULT;
        final int bookId = pool[RANDOM.nextInt(pool.length)];
        final Item book = new Item(bookId, (short) 0, (short) 1);
        book.setFlag(EnhanceConfig7.SCROLL_SYNERGY_FLAG); // untradeable（CONTRACT-7 §族 17）
        InventoryManipulator.addFromDrop(c, book, true);
        log.info("[Enhance:17] scroll synergy success player={} book={} untradeable=true", chr.getName(), bookId);
        return RESULT_SUCCESS;
    }

    /**
     * 族 18 — 物品罐 itemPot（CONTRACT-7 §族 18）。
     * 输入：cashId 为 HP/MP 药水（POTION_PREFIX=200，200xxxx，USE/CASH 页）。
     * 逻辑：按 POT_HEAL_FACTOR=1.2 折算 StatEffect 的基础 HP/MP 值 → chr.addMPHP 恢复 → 消耗药水×1。
     * 显式预留（诚实边界）：药剂罐容量 / 自动填充 / 时效属客户端 UI 持久状态，s9 玩家无 potionPot
     * 容量字段 → 本版仅落地“拖入药水→回血回蓝 120%”核心效果，容量/填充/时效不实现、不臆造字段。
     */
    private byte applyItemPot(Client c, Character chr, short cashSlot, int cashId, boolean preview) {
        if (!isPotion(cashId)) {
            log.warn("[Enhance:18] itemPot reject: cashId={} not a 200xxxx potion player={}", cashId, chr.getName());
            return RESULT_FAIL;
        }
        final Inventory inv = chr.getInventory(ItemConstants.getInventoryType(cashId));
        // 优先用 cashSlot 精确定位用户拖入的那格药水，找不到再退化为按 itemId 查第一格。
        Item potion = (inv != null && cashSlot > 0) ? inv.getItem(cashSlot) : null;
        if (potion == null || potion.getItemId() != cashId) {
            potion = inv != null ? inv.findById(cashId) : null;
        }
        if (potion == null || potion.getQuantity() < 1) {
            log.warn("[Enhance:18] itemPot reject: potion itemId={} not found player={}", cashId, chr.getName());
            return RESULT_FAIL;
        }
        // 读出药水基础恢复量（StatEffect：固定值 + 最大 HP/MP 百分比）；无 WZ 效果数据时按 0 处理，不崩。
        final StatEffect eff = ItemInformationProvider.getInstance().getItemEffect(cashId);
        final int fixedHp = eff == null ? 0 : eff.getHp();
        final int fixedMp = eff == null ? 0 : eff.getMp();
        final double hpRate = eff == null ? 0 : eff.getHpRate();
        final double mpRate = eff == null ? 0 : eff.getMpRate();
        final int baseHp = fixedHp + (int) (chr.getCurrentMaxHp() * hpRate);
        final int baseMp = fixedMp + (int) (chr.getCurrentMaxMp() * mpRate);
        if (preview) {
            return RESULT_SUCCESS;
        }
        final int healHp = (int) Math.round(baseHp * EnhanceConfig7.POT_HEAL_FACTOR);
        final int healMp = (int) Math.round(baseMp * EnhanceConfig7.POT_HEAL_FACTOR);
        chr.addMPHP(healHp, healMp); // 内部 updateHpMp 会按 0..当前最大 HP/MP 夹取
        consumeItem(c, chr, cashId, 1, (byte) ITEM_POT);
        log.info("[Enhance:18] itemPot success player={} potion={} baseHp={} baseMp={} healHp={} healMp={} factor={}",
                chr.getName(), cashId, baseHp, baseMp, healHp, healMp, EnhanceConfig7.POT_HEAL_FACTOR);
        // 容量/自动填充/时效：s9 无字段 → 显式预留（见方法注释诚实边界）。
        return RESULT_SUCCESS;
    }

    /**
     * 族 19 — 大师作品/神奇铁砧 MasterPiece（CONTRACT-7 §族 19）。
     * 输入：cashId=5062400 铁砧 + equipSlot 功能件（equip）+ matSlot 外形件（Equip）。
     * 校验：铁砧背包 ≥1；功能件/外形件均为 Equip、两件不同槽、同部位白名单
     *       （MASTERPIECE_ALLOWED_PARTS）、同性别或通用、非 Zero 武器。
     *       （s9 的 Equip/ItemInformationProvider 无性别/Zero 标记 API → 这两项按诚实边界显式预留，
     *        仅以“同部位白名单 + 不同槽 + 均为 Equip”校验，不臆造字段/接口。）
     * 逻辑：100% 成功 → 消耗外形件（matSlot）+ 铁砧×1 → 保留功能件全部属性、产出功能件本体。
     * 显式预留（诚实边界）：s9 Equip 无外观/skin 字段，无法把外形件 itemid 同步为外观；
     *      本版实现“保留功能件属性、消耗外形件与铁砧、产出功能件本体”，外观同步留待有字段版本。
     *
     * @param functionalEquip equipSlot 上的功能件（输出本体，属性全部保留）
     * @param appearanceSlot  外形件所在的 EQUIP 槽位（matSlot）
     * @param functionalSlot  功能件槽位（equipSlot），用于确保两件不同
     */
    private byte applyMasterpiece(Client c, Character chr, int cashId, Equip functionalEquip,
                                  short appearanceSlot, short functionalSlot, boolean preview) {
        if (cashId != EnhanceConfig7.MASTERPIECE_ANVIL_ID) {
            log.warn("[Enhance:19] masterpiece reject: cashId={} != anvil={} player={}",
                    cashId, EnhanceConfig7.MASTERPIECE_ANVIL_ID, chr.getName());
            return RESULT_FAIL;
        }
        if (chr.getItemQuantity(EnhanceConfig7.MASTERPIECE_ANVIL_ID, false) < 1) {
            log.warn("[Enhance:19] masterpiece reject: no anvil player={}", chr.getName());
            return RESULT_FAIL;
        }
        final Item appearanceItem = appearanceSlot > 0 ? chr.getInventory(InventoryType.EQUIP).getItem(appearanceSlot) : null;
        if (functionalEquip == null || !(appearanceItem instanceof Equip)) {
            log.warn("[Enhance:19] masterpiece reject: need 2 equips (functionalSlot={} appearanceSlot={}) player={}",
                    functionalSlot, appearanceSlot, chr.getName());
            return RESULT_FAIL;
        }
        if (appearanceSlot == functionalSlot) {
            log.warn("[Enhance:19] masterpiece reject: same slot={} player={}", functionalSlot, chr.getName());
            return RESULT_FAIL;
        }
        final Equip appearanceEquip = (Equip) appearanceItem;
        final int funcId = functionalEquip.getItemId();
        final int appId = appearanceEquip.getItemId();
        if (!isAllowedPart(funcId) || !isAllowedPart(appId) || (funcId / 10000) != (appId / 10000)) {
            log.warn("[Enhance:19] masterpiece reject: part mismatch func={} app={} player={}",
                    funcId, appId, chr.getName());
            return RESULT_FAIL;
        }
        // 同性别或通用 / 非 Zero 武器：s9 无对应 API → 显式预留（见方法注释诚实边界）。
        if (preview) {
            return RESULT_SUCCESS;
        }
        // 先扣外形件（按槽精确删除，避免误删同 itemid 的其它 Equip）+ 铁砧×1。
        InventoryManipulator.removeFromSlot(c, InventoryType.EQUIP, appearanceSlot, (short) 1, false);
        consumeItem(c, chr, EnhanceConfig7.MASTERPIECE_ANVIL_ID, 1, (byte) MASTERPIECE);
        // 产 = 功能件本体（属性零改动，仍留在原槽；外层 modifyInventory+forceUpdateItem 做一次标准同步）。
        // 外观同步：s9 Equip 无 skin 字段 → 显式预留，不编造。
        log.info("[Enhance:19] masterpiece success player={} funcId={} appearanceConsumed={} anvilConsumed=1 "
                + "(appearance sync reserved: s9 Equip has no skin field)",
                chr.getName(), funcId, appId);
        return RESULT_SUCCESS;
    }

    /**
     * 族 20 — 灵魂收集 SoulCollector（CONTRACT-7 §族 20）。两条互斥分支：
     *  A) 碎片兑换：cashId 属于 SOUL_SHARD_IDS，持有同种 ≥SOUL_SHARD_TO_SOUL(10) → 消耗 10 →
     *     产出 1 个 Boss 魂（SOUL_RESULT_IDS 池随机；词缀/数值表 s9 无数据 → 用 id 列表随机，显式预留）。
     *  B) 装魂：equipSlot 武器 + matSlot 魂（SOUL_RESULT_IDS）→ setSoul(optionId) + watk/matk 各 +SOUL_EQUIP_ATK，
     *     覆盖旧魂（若旧 soul≠0 先减回旧 +N，避免重复叠加），100%。
     *     option 数值表无数据 → optionId 取 SOUL_RESULT_IDS 随机 id（显式预留）。
     */
    private byte applySoulCollector(Client c, Character chr, int cashId, Equip equip, short matSlot, boolean preview) {
        // ---- 分支 A：碎片兑魂 ----
        if (contains(EnhanceConfig7.SOUL_SHARD_IDS, cashId)) {
            final int have = chr.getItemQuantity(cashId, false);
            if (have < EnhanceConfig7.SOUL_SHARD_TO_SOUL) {
                log.warn("[Enhance:20] soul reject: shard={} have={} need={} player={}",
                        cashId, have, EnhanceConfig7.SOUL_SHARD_TO_SOUL, chr.getName());
                return RESULT_FAIL;
            }
            if (preview) {
                return RESULT_SUCCESS;
            }
            consumeItem(c, chr, cashId, EnhanceConfig7.SOUL_SHARD_TO_SOUL, (byte) SOUL_COLLECTOR);
            final int[] pool = EnhanceConfig7.SOUL_RESULT_IDS;
            final int soulId = pool[RANDOM.nextInt(pool.length)];
            produceItem(c, soulId, 1, (byte) SOUL_COLLECTOR);
            log.info("[Enhance:20] soul shard exchange success player={} shard={} soul={} "
                    + "(soul option table unavailable: reserved)", chr.getName(), cashId, soulId);
            return RESULT_SUCCESS;
        }

        // ---- 分支 B：装魂到武器 ----
        if (equip == null || !ItemConstants.isWeapon(equip.getItemId())) {
            log.warn("[Enhance:20] soul reject: equipSlot has no weapon player={} equipId={}",
                    chr.getName(), equip == null ? 0 : equip.getItemId());
            return RESULT_FAIL;
        }
        final Item soulItem = findSoulItem(chr, matSlot);
        if (soulItem == null) {
            log.warn("[Enhance:20] soul reject: no soul item at matSlot={} player={}", matSlot, chr.getName());
            return RESULT_FAIL;
        }
        if (preview) {
            return RESULT_SUCCESS;
        }
        // 先扣魂（gainItem 负数自带 modifyInventory），再写装备字段。
        consumeItem(c, chr, soulItem.getItemId(), 1, (byte) SOUL_COLLECTOR);
        final int[] pool = EnhanceConfig7.SOUL_RESULT_IDS;
        final int optionId = pool[RANDOM.nextInt(pool.length)]; // s9 无 option 数值表 → 用配置 id 随机（显式预留）
        final int oldSoul = equip.getSoul();
        if (oldSoul != 0) {
            // 覆盖旧魂：先减回旧魂曾给的加成，避免 +N 无限叠加（数值来自配置，非 CMS192 官方）。
            equip.setWatk((short) (equip.getWatk() - EnhanceConfig7.SOUL_EQUIP_ATK));
            equip.setMatk((short) (equip.getMatk() - EnhanceConfig7.SOUL_EQUIP_ATK));
        }
        equip.setSoul(optionId);
        equip.setWatk((short) (equip.getWatk() + EnhanceConfig7.SOUL_EQUIP_ATK));
        equip.setMatk((short) (equip.getMatk() + EnhanceConfig7.SOUL_EQUIP_ATK));
        log.info("[Enhance:20] soul equip success player={} weapon={} oldSoul={} newSoul={} atk+={}",
                chr.getName(), equip.getItemId(), oldSoul, optionId, EnhanceConfig7.SOUL_EQUIP_ATK);
        return RESULT_SUCCESS;
    }

    // -------------------------------------------------------------------------
    // 14..20 公共小工具（材料定位 / 权重随机 / 消耗产出）
    // -------------------------------------------------------------------------

    /** 消耗 qty 个 itemId（gainItem 负数删除自带 modifyInventory，见类注释核实记录）。 */
    private void consumeItem(Client c, Character chr, int itemId, int qty, byte action) {
        c.getAbstractPlayerInteraction().gainItem(itemId, (short) -qty, false);
        log.info("[Enhance:{}] consume player={} itemId={} qty={}", action & 0xFF, chr.getName(), itemId, qty);
    }

    /** 产出 qty 个 itemId（gainItem 正数 addFromDrop 自带 modifyInventory）。 */
    private void produceItem(Client c, int itemId, int qty, byte action) {
        c.getAbstractPlayerInteraction().gainItem(itemId, (short) qty, false);
        log.info("[Enhance:{}] produce player={} itemId={} qty={}", action & 0xFF,
                c.getPlayer() == null ? "?" : c.getPlayer().getName(), itemId, qty);
    }

    /**
     * 第二材料校验：优先检查 matSlot 指向的 USE/CASH 道具是否为 itemId（且不超持有量），
     * 客户端未填 matSlot（=0）时退化为“同种 itemId 持有 ≥need”的数量校验。
     */
    private boolean hasSecondMaterial(Client c, Character chr, short matSlot, int itemId, int need) {
        if (chr.getItemQuantity(itemId, false) < need) {
            return false;
        }
        if (matSlot > 0) {
            Item atSlot = null;
            for (InventoryType t : new InventoryType[]{InventoryType.USE, InventoryType.CASH}) {
                Item it = chr.getInventory(t).getItem(matSlot);
                if (it != null && it.getItemId() == itemId) {
                    atSlot = it;
                    break;
                }
            }
            // matSlot 指向了别的东西时不可盲信槽位；只要同种数量足够即放行（槽位仅为提示）。
            if (atSlot == null) {
                log.info("[Enhance] second material slot hint mismatch (matSlot={} itemId={} player={}), "
                        + "fallback to quantity check", matSlot, itemId, chr.getName());
            }
        }
        return true;
    }

    /** 按 (itemId, weight) 整数权重池随机一个 itemId。 */
    private int rollByWeight(int[][] pool) {
        int total = 0;
        for (int[] e : pool) total += e[1];
        int roll = RANDOM.nextInt(Math.max(1, total));
        for (int[] e : pool) {
            roll -= e[1];
            if (roll < 0) return e[0];
        }
        return pool[pool.length - 1][0];
    }

    /** int 数组包含判定。 */
    private boolean contains(int[] arr, int v) {
        for (int x : arr) {
            if (x == v) return true;
        }
        return false;
    }

    /** 204 前缀卷轴输入判定（USE 页 204xxx，且非卷轴协同产物）。 */
    private boolean isScrollInput(int itemId) {
        return itemId / 100 == EnhanceConfig7.SCROLL_SYNERGY_PREFIX
                && !contains(EnhanceConfig7.SCROLL_SYNERGY_RESULT, itemId);
    }

    /** HP/MP 药水判定（200xxxx）。 */
    private boolean isPotion(int itemId) {
        return itemId / 10000 == EnhanceConfig7.POTION_PREFIX;
    }

    /** 铁砧部位白名单判定（itemId / 10000 前缀）。 */
    private boolean isAllowedPart(int itemId) {
        return contains(EnhanceConfig7.MASTERPIECE_ALLOWED_PARTS, itemId / 10000);
    }

    /** 按槽位找魂道具；matSlot<=0 或槽位不匹配时退化为“任意 CASH/USE 魂道具”。 */
    private Item findSoulItem(Character chr, short matSlot) {
        InventoryType[] types = {InventoryType.CASH, InventoryType.USE};
        if (matSlot > 0) {
            for (InventoryType t : types) {
                Item it = chr.getInventory(t).getItem(matSlot);
                if (it != null && contains(EnhanceConfig7.SOUL_RESULT_IDS, it.getItemId())) {
                    return it;
                }
            }
        }
        for (InventoryType t : types) {
            for (Item it : chr.getInventory(t).list()) {
                if (it != null && contains(EnhanceConfig7.SOUL_RESULT_IDS, it.getItemId())) {
                    return it;
                }
            }
        }
        return null;
    }

    // =========================================================================
    // 魔方族（1..9）原有逻辑（保持不变）
    // =========================================================================

    /**
     * 魔方族（1..9）：按 CashOperationHandler 0x40 口径随机 1..50 写 5 条潜能行。
     * 黑魔方(2)/白附加(5) 的 mode=1 预览不写装备，仅填 snapshot；mode=2 应用结果。
     * 白金(3)/通用神奇(6) 的范围按装备等级把潜能拉满。
     *
     * @return 结果码（RESULT_SUCCESS / RESULT_FAIL）
     */
    private byte applyCube(byte action, Equip equip, EquipSnapshot snapshot, byte mode,
                           int chrId, short equipSlot, int cashId) {
        final Random r = new Random();
        final String cacheKey = chrId + ":" + equipSlot;

        if (mode == MODE_PREVIEW) {
            // 预览：只生成候选值到 snapshot，不动 equip（黑/白附加的 Before/After 选择）。
            rollPotential(r, equip, snapshot, action, cashId);
            PREVIEW_CACHE.put(cacheKey, snapshot.copy());
            return RESULT_SUCCESS;
        }

        if (mode == MODE_APPLY_PREVIEW) {
            // 应用预览：取回上一包预览值，确保 Before/After 数值一致。
            final EquipSnapshot cached = PREVIEW_CACHE.remove(cacheKey);
            if (cached == null) {
                // 无预览记录（客户端乱序/未预览直接应用）：回退到即时重随机，不崩。
                log.info("[Enhance] apply-preview without cache, fallback to fresh roll action={} key={}",
                        action & 0xFF, cacheKey);
                rollPotential(r, equip, snapshot, action, cashId);
            } else {
                snapshot.copyFrom(cached);
            }
        } else {
            // mode=0：直接执行，即时重随机。
            rollPotential(r, equip, snapshot, action, cashId);
        }

        // 把最终数值写回 Equip（预览模式不会走到这里）。
        equip.setPotential1(snapshot.potential1);
        equip.setPotential2(snapshot.potential2);
        equip.setPotential3(snapshot.potential3);
        equip.setBonusPotential1(snapshot.bonusPotential1);
        equip.setBonusPotential2(snapshot.bonusPotential2);
        equip.setBonusPotential3(snapshot.bonusPotential3);
        equip.setPotState(snapshot.potState);   // 2026-11-25 197 独立品级
        equip.setAddState(snapshot.addState);
        return RESULT_SUCCESS;
    }

    /**
     * 按族别与装备等级生成 5 条潜能候选值。
     * 2026-11-25 197 同步：候选 id 从 ItemOptionData（197 ItemOption.img 的 1..750 option id）
     * 随机取，不再用旧的 1..50 占位 id；品级由 rollPotentialState 独立生成并写回 Equip。
     * tier-up/逃逸概率来自 EnhanceConfig，仅决定「该行是否取高价值 option」。
     */
    private void rollPotential(Random r, Equip equip, EquipSnapshot snapshot, byte action, int cashId) {
        final List<Integer> optionIds = org.gms.server.ItemOptionData.getInstance().getAllIds();
        final boolean maxOut = (action == CUBE_PLATINUM || action == CUBE_MIRACLE);
        if (maxOut) {
            // 白金/惊人魔方：潜能拉满——取高价值 option id（301 爆击/306 攻击%/401 无视/601 BOSS），
            // 数据来自 197 ItemOption.img；无数据时回退旧 POTENTIAL_MAX。
            int[] high = {301, 306, 401, 601, 11};
            snapshot.potential1 = pickOption(r, optionIds, high, 0);
            snapshot.potential2 = pickOption(r, optionIds, high, 1);
            snapshot.potential3 = pickOption(r, optionIds, high, 2);
            snapshot.bonusPotential1 = pickOption(r, optionIds, high, 3);
            snapshot.bonusPotential2 = pickOption(r, optionIds, high, 4);
            // 品级拉满（SS=4 / 附加=20）——写入快照，由 applyCube 在非预览时落到 Equip。
            snapshot.potState = 4;
            snapshot.addState = 20;
            return;
        }

        final double[] tierUp = tierUpRates(action);
        // 装备等级越高，逃逸概率档越高；用 equip level 近似（ItemInformationProvider 的
        // equipLevelReq 需额外依赖，此处用装备自身 level 作轻量近似，避免额外查表）。
        final double escapeRate = escapeRate(equip.getLevel());

        snapshot.potential1 = rollLine(r, tierUp, escapeRate, optionIds);
        snapshot.potential2 = rollLine(r, tierUp, escapeRate, optionIds);
        snapshot.potential3 = rollLine(r, tierUp, escapeRate, optionIds);
        // bonus 行用同一概率表（附加魔方走 ADDITIONAL 表）。
        final double[] bonusTierUp = (action == CUBE_ADDITIONAL || action == CUBE_WHITE)
                ? EnhanceConfig.CUBE_TIER_UP_ADDITIONAL : tierUp;
        snapshot.bonusPotential1 = rollLine(r, bonusTierUp, escapeRate, optionIds);
        snapshot.bonusPotential2 = rollLine(r, bonusTierUp, escapeRate, optionIds);
        // 普通魔方品级：本端口径 potState=1..4（B/A/S/SS），addState=16+grade。
        int grade;
        if (EnhanceConfig.FULL_POTENTIAL_ROLL) {
            // [2026-12-07] 197 完整逐档状态机（Equip.java:1313-1331 移植）：
            // 按当前品级升/降一级，受 flag 的品级上限与"等级下降"影响，不再一次性跳到 SS。
            int flag = PotentialRollConfig.defaultPotentialFlag(cashId);
            int maxState = PotentialRollConfig.maxState(flag);
            // 197 getChance(itemid, state-16)：按当前品级选对应档概率（千分比→本端0..1）。
            int rank = Math.max(1, Math.min(3, snapshot.potState));
            int ratePerMil = potentialRatePerMil(action, cashId, rank);
            int roll = r.nextInt(1000);
            int delta = (roll < ratePerMil) ? 1 : 0;
            if (delta == 0 && (flag & PotentialRollConfig.F_DOWN) != 0
                    && r.nextInt(1000) < ratePerMil + 200) {
                delta = -1;  // 197 :1319-1321 等级下降
            }
            int next = snapshot.potState + delta;
            if (next < 1 || next > maxState) next = snapshot.potState;  // 197 :1325 上限/下限钳制
            grade = next;
        } else {
            // 旧简化模型（回滚用）：max(tierUp) 一次性跳级。
            final double upRate = Math.max(tierUp[0], Math.max(tierUp[1], tierUp[2]));
            grade = r.nextDouble() < upRate ? 4 : (1 + r.nextInt(3));
        }
        snapshot.potState = grade;
        snapshot.addState = 16 + grade;
    }

    /**
     * 从 197 ItemOptionData 的 option id 池里挑一条：优先用给定高价值 id（若数据里有），
     * 否则从全集随机。无数据（ItemOption.img 未加载）时回退旧 POTENTIAL_MAX，保证不崩。
     */
    private int pickOption(Random r, List<Integer> optionIds, int[] high, int idx) {
        if (optionIds != null && !optionIds.isEmpty()) {
            if (idx < high.length && optionIds.contains(high[idx])) return high[idx];
            return optionIds.get(r.nextInt(optionIds.size()));
        }
        return high[idx < high.length ? idx : 0];
    }

    /** 生成单条潜能行：命中 tier-up/逃逸时给高价值 option，否则从 197 option 池随机。 */
    private int rollLine(Random r, double[] tierUp, double escapeRate, List<Integer> optionIds) {
        final double upRate = Math.max(tierUp[0], Math.max(tierUp[1], tierUp[2]));
        final double chance = Math.max(upRate, escapeRate);
        if (r.nextDouble() < chance) {
            return pickOption(r, optionIds, new int[]{301, 306, 401, 601}, r.nextInt(4));
        }
        if (optionIds != null && !optionIds.isEmpty()) {
            return optionIds.get(r.nextInt(optionIds.size()));
        }
        return r.nextInt(EnhanceConfig.POTENTIAL_RANDOM_BOUND) + 1;
    }

    /** [2026-12-07] 逐档 roll 的概率（千分比）：取当前品级对应档，与展示同源 EnhanceConfig。 */
    private int potentialRatePerMil(byte action, int cashId, int rank) {
        double[] tierUp = tierUpRates(action);
        int idx = Math.max(0, Math.min(tierUp.length - 1, rank - 1));
        return (int)Math.round(tierUp[idx] * 1000);
    }

    /** 按魔方族别选择 tier-up 概率表。 */
    private double[] tierUpRates(byte action) {
        switch (action) {
            case CUBE_BLACK:
                return EnhanceConfig.CUBE_TIER_UP_BLACK;
            case CUBE_ADDITIONAL:
            case CUBE_WHITE:
                return EnhanceConfig.CUBE_TIER_UP_ADDITIONAL;
            case CUBE_RED:
            default:
                // 通用神奇/超级/六角/10 周年按红魔方公示口径（192 实测不可取证，可单点改）。
                return EnhanceConfig.CUBE_TIER_UP_RED;
        }
    }

    /** 按装备等级近似逃逸档：等级越高取更高档，全部来自 EnhanceConfig。 */
    private double escapeRate(byte equipLevel) {
        if (equipLevel >= EnhanceConfig.ESCAPE_TIER_LEGENDARY_LEVEL) {
            return EnhanceConfig.ESCAPE_RATE_LEGENDARY;
        }
        if (equipLevel >= EnhanceConfig.ESCAPE_TIER_UNIQUE_LEVEL) {
            return EnhanceConfig.ESCAPE_RATE_UNIQUE;
        }
        if (equipLevel >= EnhanceConfig.ESCAPE_TIER_EPIC_LEVEL) {
            return EnhanceConfig.ESCAPE_RATE_EPIC;
        }
        return EnhanceConfig.ESCAPE_RATE_RARE;
    }

    /**
     * 金锤/白金锤（10/11）：参考 UseCashItemHandler 557 金锤逻辑。
     * vicious < 2 时 setVicious(+1)、setUpgradeSlots(+1)。白金锤必成功；
     * 金锤按 EnhanceConfig.HAMMER_SUCCESS_GOLD 判定，失败 result=0、不改装备。
     */
    private byte applyHammer(byte action, Equip equip, EquipSnapshot snapshot, byte mode, String playerName) {
        if (mode == MODE_PREVIEW) {
            // 预览：不改装备，回包展示“+1 槽”的预期值。
            snapshot.slots = equip.getUpgradeSlots() + 1;
            snapshot.vicious = equip.getVicious() + 1;
            return RESULT_SUCCESS;
        }
        if (equip.getVicious() >= 2) {
            log.info("[Enhance] hammer rejected: vicious>=2 player={}", playerName);
            return RESULT_FAIL;
        }
        final double rate = (action == HAMMER_WHITE)
                ? EnhanceConfig.HAMMER_SUCCESS_WHITE : EnhanceConfig.HAMMER_SUCCESS_GOLD;
        if (new Random().nextDouble() >= rate) {
            log.info("[Enhance] hammer failed by rate={} player={}", rate, playerName);
            return RESULT_FAIL;
        }
        // 执行/应用：与 UseCashItemHandler 635-649 一致。
        equip.setVicious(equip.getVicious() + 1);
        equip.setUpgradeSlots(equip.getUpgradeSlots() + 1);
        log.info("[Enhance] hammer success action={} player={} vicious={} slots={}",
                action, playerName, equip.getVicious(), equip.getUpgradeSlots());
        return RESULT_SUCCESS;
    }

    /**
     * 潜能印章 / 附加印章（12/13）：给 equip 增加一条潜能（若 <3 条写下一个空 potential 槽）。
     * 附加印章写 bonus 行（<2 条），潜能印章写主 potential 行（<3 条）。
     */
    private byte applyStamp(byte action, Equip equip, EquipSnapshot snapshot, byte mode) {
        if (action == POTENTIAL_STAMP) {
            if (equip.getPotential1() == 0) {
                if (mode != MODE_PREVIEW) equip.setPotential1(EnhanceConfig.POTENTIAL_MAX);
                snapshot.potential1 = EnhanceConfig.POTENTIAL_MAX;
            } else if (equip.getPotential2() == 0) {
                if (mode != MODE_PREVIEW) equip.setPotential2(EnhanceConfig.POTENTIAL_MAX);
                snapshot.potential2 = EnhanceConfig.POTENTIAL_MAX;
            } else if (equip.getPotential3() == 0) {
                if (mode != MODE_PREVIEW) equip.setPotential3(EnhanceConfig.POTENTIAL_MAX);
                snapshot.potential3 = EnhanceConfig.POTENTIAL_MAX;
            } else {
                // 已满 3 条：无空槽可写，失败。
                return RESULT_FAIL;
            }
        } else {
            if (equip.getBonusPotential1() == 0) {
                if (mode != MODE_PREVIEW) equip.setBonusPotential1(EnhanceConfig.POTENTIAL_MAX);
                snapshot.bonusPotential1 = EnhanceConfig.POTENTIAL_MAX;
            } else if (equip.getBonusPotential2() == 0) {
                if (mode != MODE_PREVIEW) equip.setBonusPotential2(EnhanceConfig.POTENTIAL_MAX);
                snapshot.bonusPotential2 = EnhanceConfig.POTENTIAL_MAX;
            } else {
                return RESULT_FAIL;
            }
        }
        return RESULT_SUCCESS;
    }

    // -------------------------------------------------------------------------
    // 公共：消耗 / 持久化 / 回包
    // -------------------------------------------------------------------------

    /**
     * 消耗道具：cashSlot>0 且 cashId 有效（在 CASH 容器存在）时移除 1 个。
     * 参考 CashOperationHandler / UseCashItemHandler 的 removeById 消耗模式。
     * 仅用于魔方/锤/印章族；14..20 各族用自己的精确消耗逻辑。
     */
    private void consumeCashItem(Client c, Character chr, short cashSlot, int cashId, byte action) {
        if (cashSlot <= 0 || cashId <= 0) {
            return;
        }
        final Item cashItem = chr.getInventory(InventoryType.CASH).getItem(cashSlot);
        if (cashItem == null || (cashItem.getItemId() != cashId && cashItem.getCashId() != cashId)) {
            log.info("[Enhance] consume skipped: cashSlot={} cashId={} mismatch action={} player={}",
                    cashSlot, cashId, action & 0xFF, chr.getName());
            return;
        }
        InventoryManipulator.removeById(c, InventoryType.CASH, cashId, 1, false, true);
        log.info("[Enhance] consumed cash item action={} itemId={} player={}", action & 0xFF, cashId, chr.getName());
    }

    /**
     * DB 全量回写（照抄 CashOperationHandler 0x40，行 103-118）：
     * 遍历所有 InventoryType 收集全量物品，经 ItemFactory.INVENTORY.saveItems 重建，
     * 保证只改一件装备不会删掉其它物品。14..20 无 equip 族同样走这里落库。
     */
    private void persistInventory(Character chr, byte action) {
        try (Connection con = DatabaseConnection.getConnection()) {
            List<Pair<Item, InventoryType>> itemsWithType = new ArrayList<>();
            for (InventoryType invType : InventoryType.values()) {
                Inventory inv = chr.getInventory(invType);
                if (inv == null) {
                    continue;
                }
                for (Item invItem : inv.list()) {
                    itemsWithType.add(new Pair<>(invItem, invType));
                }
            }
            ItemFactory.INVENTORY.saveItems(itemsWithType, chr.getId(), con);
            // 顺带把角色主体落库（与契约“改完 Equip 后同样持久化”一致；药罐回血也借此存档）。
            chr.saveCharToDB();
        } catch (Exception e) {
            // 失败原因必须留 INFO/ERROR 级日志，便于线上排障。
            log.error("[Enhance] persist failed action={} player={}", action & 0xFF, chr.getName(), e);
        }
    }

    /** 统一回包：委托 PacketCreator.sendEnhanceResult 构造 0x371E。 */
    private void sendResult(Client c, byte action, byte result, short equipSlot, EquipSnapshot s, int cashId) {
        // [TMS282 2026-12-06] 动画/概率/消耗：按族给出真实语义值（不臆造）。
        // animType: 1=魔方族潜能升阶(GradeUp) 2=星力 3=卷轴结果；失败/未知族 0。
        byte animType = 0;
        int successRate = 0, cost = 0;
        byte bonus = 0;
        if (result == RESULT_SUCCESS) {
            if (action >= CUBE_RED && action <= ADDITIONAL_STAMP) {
                animType = 1;  // 潜能升阶帧 UIWindow2Enh/Effect/GradeUp
                // [2026-12-07 二次翻案] 展示概率必须与本端实际 roll 同源，才不误导玩家：
                // 本端 roll 全链路(tierUpRates→rollPotential→rollLine)只认 EnhanceConfig，
                // 197 CubeConfig 是 Java 默认值且被 cube.properties 覆盖，与本端 roll 脱节。
                // 故改用 tierUpRates(action)（即 EnhanceConfig.CUBE_TIER_UP_*），按当前品级选档。
                // 修 rank bug：本端 potState 已是 1..4(B/A/S/SS)，非197的17..20，直接 -1 索引。
                double[] tierUp = tierUpRates(action);
                int idx = Math.max(0, Math.min(tierUp.length - 1, s.potState - 1));
                successRate = (int)Math.round(tierUp[idx] * 1000);  // 概率→0.1%单位：6%=60→显示6.0%
            } else if (action == STAR_FORCE) {
                animType = 2;
                // 成功率/消耗取服务端权威 StarForceConfig（与扣费同源，非客户端臆造）。
                int stars = s.starForce;
                successRate = org.gms.net.server.channel.handlers.StarForceConfig.baseRatePerMil(stars);
                cost = org.gms.net.server.channel.handlers.StarForceConfig.starCost(s.reqLevel, stars);
            } else if (action >= 10 && action <= 11) {
                animType = 3;  // 锤子类结果演出
            } else if (action == FLAME) {
                animType = 6;  // 火焰/火花族：客户端播绽放帧（197/280烟花真像素不可得，替代素材）
            }
        }
        c.sendPacket(PacketCreator.sendEnhanceResult(
                action, result, equipSlot,
                s.potential1, s.potential2, s.potential3,
                s.bonusPotential1, s.bonusPotential2,
                s.spark, s.soul, s.starForce, s.vicious, s.slots,
                animType, successRate, cost, bonus));
    }

    /**
     * 装备增强字段快照（与回包 5×short + spark/soul/starForce/vicious/slots 一一对应）。
     * 预览模式用独立快照，避免污染真实 Equip。
     */
    private static final class EquipSnapshot {
        int potential1, potential2, potential3, bonusPotential1, bonusPotential2, bonusPotential3;
        int spark, soul, starForce, vicious, slots;
        int potState, addState;  // 2026-11-25 197 独立品级（预览不改 Equip，随快照走）
        int reqLevel;            // [TMS282 2026-12-06] 装备需求等级(itemLevel)，供星力概率/消耗预览计算

        static EquipSnapshot of(Equip e) {
            EquipSnapshot s = new EquipSnapshot();
            s.potential1 = e.getPotential1();
            s.potential2 = e.getPotential2();
            s.potential3 = e.getPotential3();
            s.bonusPotential1 = e.getBonusPotential1();
            s.bonusPotential2 = e.getBonusPotential2();
            s.bonusPotential3 = e.getBonusPotential3();
            s.potState = e.getPotState();
            s.addState = e.getAddState();
            s.spark = e.getSpark();
            s.soul = e.getSoul();
            s.starForce = e.getStarForce();
            s.vicious = e.getVicious();
            s.slots = e.getUpgradeSlots();
            s.reqLevel = e.getItemLevel();
            return s;
        }

        /** 空快照（无装备/失败时回全 0）。 */
        EquipSnapshot() {
        }

        /** 便于失败的空快照复用。 */
        static EquipSnapshot empty() {
            return new EquipSnapshot();
        }

        /** 复制一份，用于预览暂存（避免后续被复用修改）。 */
        EquipSnapshot copy() {
            EquipSnapshot c = new EquipSnapshot();
            c.copyFrom(this);
            return c;
        }

        /** 用另一份快照覆盖本对象（应用预览结果）。 */
        void copyFrom(EquipSnapshot o) {
            this.potential1 = o.potential1;
            this.potential2 = o.potential2;
            this.potential3 = o.potential3;
            this.bonusPotential1 = o.bonusPotential1;
            this.bonusPotential2 = o.bonusPotential2;
            this.bonusPotential3 = o.bonusPotential3;
            this.potState = o.potState;
            this.addState = o.addState;
            this.spark = o.spark;
            this.soul = o.soul;
            this.starForce = o.starForce;
            this.vicious = o.vicious;
            this.slots = o.slots;
        }
    }

    /** 空快照快捷方法（类内部 sendResult 使用）。 */
    private EquipSnapshot emptySnapshot() {
        return EquipSnapshot.empty();
    }
}
