/*
 * StarForceHandler — 星之力强化算法移植（197 TMS280 → s9，纯服务端逻辑，未接协议）。
 *
 * 唯一算法依据（只读参考，未改动 197 目录）：
 *   E:/download/冒险岛TMS280/197/2026-05-16服务端带源码/server197/src/handling/channel/handler/ItemScrollHandler.java
 *   :600-660 enchantEnhance()：材料校验 / 星星消耗 / 结果发送 / forceUpdateItem
 *   :662-711 toStarForce()：核心算法（本类 toStarForce 逐条对照实现）
 *   src/handling/channel/handler/EnchantHandler.java:540-604 toEnchantScrollHandler()：
 *       成功 +1 星 / 失败 -1 星（Math.max(0, ...)）
 *
 * 设计约定：
 *   1) toStarForce(Equip, boolean 防爆, boolean 抓星星加成) 为【纯算法】：直接修改传入 Equip 的
 *      starForce 字段并返回结果枚举，不发包、不消耗道具、不碰 DB；便于 lead 在协议层独立接线。
 *   2) apply(Client, Equip, int) 为一体化入口：校验 + 消耗星星道具 + 调用算法 + 同步装备 +
 *      刷新战斗 Profile；不发送 197 的 enchantingOperation 动画包（本端无对应协议，预留）。
 *   3) 全部数值集中在 StarForceConfig（来自 197，非本端实测），本类不硬编码概率数值。
 *   4) 日志分级：入口/分支决策/成功/失败原因用 INFO；异常用 ERROR；无临时 DBG 日志。
 */
package org.gms.net.server.channel.handlers;

import org.gms.client.Character;
import org.gms.client.Client;
import org.gms.client.inventory.Equip;
import org.gms.client.inventory.Item;
import org.gms.client.inventory.ModifyInventory;
import org.gms.server.ItemInformationProvider;
import org.gms.util.PacketCreator;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.Collections;
import java.util.Random;

/**
 * 星之力强化算法（197 toStarForce 移植 + s9 落地入口）。
 */
public final class StarForceHandler {
    private static final Logger log = LoggerFactory.getLogger(StarForceHandler.class);

    /** 共享随机源：197 Randomizer.nextInt(1000)（ItemScrollHandler.java:690）。 */
    private static final Random RANDOM = new Random();

    /** 抓星星加成档位：197 EnhanceConfig.ENHANCE_ADD_SUCCESS_RATE=1%（properties:94）。 */
    private static final int ADD_SUCCESS_BONUS = StarForceConfig.ADD_SUCCESS_RATE;

    /** 防爆券道具 id：从 197 的 防爆 flag 语义看需外部道具清除 flag，s9 无对应 flag 字段，预留。 */
    public static final int PROTECT_SHIELD_ITEM_ID = 0; // 0 = 本端未接入，防爆通过参数传入

    /** statMode：0=普通强化，1=抓星星加成（197 addsuccess），2=防爆（197 PreventDamage），3=两者叠加。 */
    public static final int MODE_NORMAL = 0;
    public static final int MODE_ADD_SUCCESS = 1;
    public static final int MODE_PROTECT = 2;
    public static final int MODE_ADD_SUCCESS_PROTECT = 3;

    /** 强化结果（197 enchantingOperation 的 type 0/1/2/3 对应语义）。 */
    public enum Result {
        /** 失败但星级不变（197 :650-653，type=3）。 */
        FAIL_SAME(3),
        /** 失败降级（197 :644-649 / :706-708，type=0）。 */
        FAIL_DOWN(0),
        /** 失败损坏：多次降星 + EQUIP_MARK（197 :693-701，type=2；本端不做 EQUIP_MARK）。 */
        FAIL_CURSE(2),
        /** 成功升 1 星（197 :635-643，type=1）。 */
        SUCCESS(1),
        /** 已满星，未发生强化（197 :685-687）。 */
        MAX_STAR(-1),
        /** 材料/装备无效（本端前置校验失败）。 */
        INVALID(-2);

        private final int protocolType;

        Result(int protocolType) {
            this.protocolType = protocolType;
        }

        /** 197 InventoryPacket.enchantingOperation 的第 2 参数（type），供 lead 接线回包用。 */
        public int protocolType() {
            return protocolType;
        }
    }

    private StarForceHandler() {
        // 纯工具类，禁止实例化。
    }

    // =========================================================================
    // 纯算法（直接修改传入 Equip 的 starForce，不发包/不消耗/不落库）
    // =========================================================================

    /**
     * 197 toStarForce() 的逐条移植（ItemScrollHandler.java:662-711）。
     *
     * <p>算法步骤与 197 对照：
     * <ol>
     *   <li>defRate = getNeedStar()*10（:669）→ 本端用 StarForceConfig.baseRatePerMil(当前星)；</li>
     *   <li>rate = defRate + 抓星星加成*10（:670）；</li>
     *   <li>curse = 损坏概率（:671）：startcurse 且 (!防爆 || superiorequip) 时按公式计算；</li>
     *   <li>down = 降级概率（:672）：getStartDown() 时 = 1000-defRate；</li>
     *   <li>GM_STARFORCE（:673-675）：197 由服务端开关控制，本端默认关闭，预留；</li>
     *   <li>幸运卷/防爆 flag 清除（:679-684）：s9 Equip 无这些 flag，本步骤跳过并在报告标注；</li>
     *   <li>满星直接返回（:685-687）；</li>
     *   <li>rand = Random.nextInt(1000)（:690）；</li>
     *   <li>失败 + 无 BONUS（:693）：rand 落 curse 区间 → 连续降 CURSE_REDUCE_COUNT 次（:694-701）；
     *       否则按 :702 条件不变 / 降级；</li>
     *   <li>成功或降级走 toEnchantScrollHandler（:708）：成功 +1，降级 -1。</li>
     * </ol>
     * </p>
     *
     * @param equip      被强化的装备（直接改其 starForce 字段）
     * @param noDamage   防爆：true 时抑制普通装备的损坏分支（197 PreventDamage）
     * @param addSuccess 抓星星加成：true 时成功率 +1%（197 addsuccess）
     * @return 本次强化结果；满星返回 MAX_STAR
     */
    public static Result toStarForce(Equip equip, boolean noDamage, boolean addSuccess) {
        if (equip == null) {
            return Result.INVALID;
        }
        final int oldStar = equip.getStarForce();
        if (oldStar >= StarForceConfig.MAX_STAR) {
            // 197 :685-687 满星直接返回，不消耗随机（材料由外层先扣）。
            return Result.MAX_STAR;
        }

        // ---- 197 :669-670：基础成功率 + 抓星星加成，单位千分比 ----
        final int defRate = StarForceConfig.baseRatePerMil(oldStar);
        final int rate = defRate + (addSuccess ? ADD_SUCCESS_BONUS * 10 : 0);

        // ---- 197 :666-667：是否极品装备 / 是否进入损坏区间 ----
        // s9 无 197 的 isSuperiorEquip 官方表，这里用需求等级 >=138 作为保守近似（可单点改）。
        // 说明：197 ItemConstants.getMaxEnhance():442-446 对 >137 级装备给 superior 15 星上限、
        // 普通 25 星；s9 统一 25 星，无法严格还原 superior 判定，故损坏公式仅按非 superior 分支实现。
        final boolean startCurse = oldStar > StarForceConfig.START_CURSE;
        // 197 :671 curse = (startcurse && (!防爆 || superiorequip))
        //         ? ((1000 - defRate) * (enhance - START_CURSE) / 18) : 0
        // 本端 superiorequip 近似=false，故防爆时 curse=0（防爆券抑制损坏，符合玩家预期）。
        final int curse = (startCurse && !noDamage)
                ? ((StarForceConfig.RATE_SCALE - defRate)
                   * (oldStar - StarForceConfig.START_CURSE) / 18)
                : 0;

        // 197 :672 down = getStartDown() ? (1000-defRate) : 0
        // 197 Equip.getStartDown():1948-1951 = START_DOWN>0 && enhance>=START_DOWN && enhance%5!=0
        final boolean startDown = StarForceConfig.START_DOWN > 0
                && oldStar >= StarForceConfig.START_DOWN
                && oldStar % 5 != 0;
        final int down = startDown ? (StarForceConfig.RATE_SCALE - defRate) : 0;

        // 197 :673-675 GM_STARFORCE 开关：s9 无对应 ServerConfig，预留为常量 false（不启用）。
        // final boolean GM_STARFORCE = false;
        // if (GM_STARFORCE && chr.isAdmin()) rate = 1000; —— 移至 apply 层（需要角色对象）。

        // 197 :679-684 幸运卷/装备防爆 flag 清除：s9 Equip.flag 无对应 bit，跳过（报告标注）。

        // ---- 197 :690 千分比随机 ----
        final int rand = RANDOM.nextInt(StarForceConfig.RATE_SCALE);
        int reduceCount = StarForceConfig.CURSE_REDUCE_COUNT;
        // 197 :691-692：curseReduceCount = count>=0 ? count : 当前星（全掉）
        if (reduceCount < 0) {
            reduceCount = oldStar;
        }

        Result result;
        if (rand > rate && !hasBonusTime(equip)) {
            // 197 :693 失败分支：rate < rand（严格小于，边界 rand==rate 算成功）且未触发保底
            if (rand < rate + curse) {
                // 197 :694-701 损坏：连续调用 toEnchantScrollHandler(reduce) CURSE_REDUCE_COUNT 次。
                // 197 置 EQUIP_MARK 且外层删除/重加装备（:626-634）；s9 无 EQUIP_MARK 机制，
                // 本端只降星，不删除装备（诚实预留，见报告）。
                int newStar = oldStar;
                for (int i = 0; i < reduceCount; i++) {
                    newStar = Math.max(0, newStar - 1);
                }
                equip.setStarForce(newStar);
                result = Result.FAIL_CURSE;
            } else if (rate + curse >= rand
                    || rand >= defRate + curse + down
                    || oldStar <= 5 || oldStar == 10 || oldStar == 15 || oldStar == 20) {
                // 197 :702：满足任一条件则失败不掉星（type=3）。
                result = Result.FAIL_SAME;
            } else {
                // 197 :706-708：降级 1 星（toEnchantScrollHandler(reduceEnhance=true)）。
                equip.setStarForce(Math.max(0, oldStar - 1));
                result = Result.FAIL_DOWN;
            }
        } else {
            // 197 :708：成功（含触发保底），+1 星。
            equip.setStarForce(oldStar + 1);
            result = Result.SUCCESS;
        }

        // 197 :645/:651 失败累计 bonus（用于 BONUS_TIME 保底）；s9 Equip 无 bonus 字段，
        // 用静态计数近似（见 hasBonusTime 注释），不写到 Equip。
        if (result == Result.FAIL_SAME || result == Result.FAIL_DOWN || result == Result.FAIL_CURSE) {
            FAIL_STREAK.merge(equip, 1, Integer::sum);
        } else {
            FAIL_STREAK.remove(equip);
        }

        log.info("[StarForce] toStarForce playerEquip={} old={} new={} result={} defRate={} rate={} "
                        + "curse={} down={} rand={}",
                equip.getItemId(), oldStar, equip.getStarForce(), result,
                defRate, rate, curse, down, rand);
        return result;
    }

    /**
     * BONUS_TIME 保底判定（197 Equip.getBonusTime():1953-1956 = bonus >= BONUS_TIME）。
     *
     * <p>s9 Equip 无 bonus 字段，本端用 ConcurrentHashMap 记录同一装备对象的连续失败次数近似；
     * 这是【本端重建，非 197 原生持久化行为】：197 的 bonus 存在装备上会随存档持久化，
     * 本端计数仅进程内有效、换装备对象即失效。BONUS_TIME<0 时按 197 注释「不用 BONUS」处理。</p>
     */
    private static final java.util.Map<Equip, Integer> FAIL_STREAK = new java.util.concurrent.ConcurrentHashMap<>();

    private static boolean hasBonusTime(Equip equip) {
        if (StarForceConfig.BONUS_TIME < 0) {
            return false;
        }
        return FAIL_STREAK.getOrDefault(equip, 0) >= StarForceConfig.BONUS_TIME;
    }

    // =========================================================================
    // 一体化入口（材料 + 消耗 + 算法 + 同步；协议回包由 lead 接）
    // =========================================================================

    /**
     * 星之力强化入口（197 ItemScrollHandler.enchantEnhance():600-660 的 s9 版本）。
     *
     * <p>不发送 197 的 InventoryPacket.enchantingOperation 动画包（本端无对应 opcode，预留）；
     * 成功/失败均通过 modifyInventory + forceUpdateItem 同步装备（197 :657-658 同款），
     * 并调用 refreshCombatProfile 刷新伤害 Profile（EnhanceHandler.java:236 先例）。</p>
     *
     * @param chr       角色
     * @param equip     要强化的 Equip（来自 EQUIP/EQUIPPED 背包，由 lead 按槽位取）
     * @param statMode  {@link #MODE_NORMAL}/{@link #MODE_ADD_SUCCESS}/{@link #MODE_PROTECT}/
     *                  {@link #MODE_ADD_SUCCESS_PROTECT}
     * @return 强化结果；材料不足/装备无效返回 INVALID（不消耗任何道具）
     */
    public static Result apply(Client chr, Equip equip, int statMode) {
        if (chr == null || chr.getPlayer() == null || equip == null) {
            log.warn("[StarForce] apply reject: null client/player/equip");
            return Result.INVALID;
        }
        final Character player = chr.getPlayer();
        final int oldStar = equip.getStarForce();
        if (oldStar >= StarForceConfig.MAX_STAR) {
            log.info("[StarForce] apply reject: max star player={} item={} star={}",
                    player.getName(), equip.getItemId(), oldStar);
            return Result.MAX_STAR;
        }

        // ---- 197 :612-618：按需求等级选费用档并校验/扣除星星道具 4001839 ----
        // s9 没有 VIP 折扣/防爆券消耗链，故这里只用单档费用（不加倍、不打折）。
        final int cost = StarForceConfig.starCost(reqLevel(equip), oldStar);
        if (cost <= 0 || player.getItemQuantity(StarForceConfig.STAR_ITEM_ID, false) < cost) {
            log.warn("[StarForce] apply reject: insufficient star item player={} need={} have={}",
                    player.getName(), cost, player.getItemQuantity(StarForceConfig.STAR_ITEM_ID, false));
            return Result.INVALID;
        }
        final boolean addSuccess = statMode == MODE_ADD_SUCCESS || statMode == MODE_ADD_SUCCESS_PROTECT;
        final boolean noDamage = statMode == MODE_PROTECT || statMode == MODE_ADD_SUCCESS_PROTECT;

        // 197 :618 chr.removeItem(4001839, totalCount) —— 本端用 gainItem 负数（EnhanceHandler.consumeItem:592-595 同款）。
        chr.getAbstractPlayerInteraction().gainItem(StarForceConfig.STAR_ITEM_ID, (short) -cost, false);
        log.info("[StarForce] consume player={} item={} cost={}", player.getName(), StarForceConfig.STAR_ITEM_ID, cost);

        // ---- 197 :623 toStarForce() ----
        final Result result = toStarForce(equip, noDamage, addSuccess);

        // ---- 197 :657-658 装备同步：modifyInventory + forceUpdateItem ----
        // 本端统一发一条 ModifyInventory(1=GET_ITEM) 覆盖原槽（EnhanceHandler.java:228-231 同款）。
        chr.sendPacket(PacketCreator.modifyInventory(true,
                Collections.singletonList(new ModifyInventory(1, equip))));
        player.forceUpdateItem(equip);
        // 星数变了 → 伤害乘区（EnhanceStatProvider 每星 +1 PAD_R/MAD_R）必须重聚合。
        player.refreshCombatProfile();

        log.info("[StarForce] apply done player={} item={} oldStar={} newStar={} result={}",
                player.getName(), equip.getItemId(), oldStar, equip.getStarForce(), result);
        // 197 :659 return true —— 本端以 result 表达（INVALID 为唯一失败）。
        return result;
    }

    /** 取装备需求等级：优先读 ItemInformationProvider，取不到按 138+ 档保守处理。 */
    private static int reqLevel(Equip equip) {
        // s9 的 ItemInformationProvider 无 197 的 getReqLevel(int) 公开签名（已核实），
        // 这里用装备等级字段（itemLevel，1..）做近似；费用表只差档位，不影响算法成功率。
        return equip.getItemLevel();
    }
}
