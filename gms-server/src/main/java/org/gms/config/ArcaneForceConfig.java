/*
 * 神秘/奥术符文【装备实例级】成长费用权威表 —— TMS 282 EquipSymbol.java 逐字移植。
 *
 * 证据来源（权威，逐字复核）：
 *   - TMS282.5/source/src/main/java/net/swordie/ms/client/character/items/EquipSymbol.java
 *     （5085 B，155 行；本机抽出副本 %TEMP%/tms282_x/EquipSymbol.java）：
 *       · getGrowthCost()          :36-39  —— EXP 消耗公式
 *       · tms282MesoCost(item, lv) :64-84  —— 282 客户端金币表（权威）
 *       · canLevelUp()             :93-96  —— 满级 ARC=20 / AUT(sacred)=11
 *   - docs/features/mystic-badge-2026-12-02/PLAN-FULL-FORCE.md 附录 C-1/C-2（:543-586）
 *     —— 费用权威公式逐字抄录 + 验算样例（1714000/1714001 lv1/5/11）。
 *
 * 设计纪律（PLAN-FULL-FORCE §5.1 / skill「玩法数值不塞部署耦合配置」）：
 *   费用表是固定的版本权威数据，不是可调运营参数，故为 public static final 工具方法，
 *   不引入 Spring/DB 依赖；业务 SQL/测试数据仍走 migration + lead dbx，本类不含 SQL。
 *
 * 号段口径（唯一权威，PLAN §1.2 / §1.4）：
 *   1712xxx = Arcane Force (ARC, 非 sacred, 满级 20)
 *   1713xxx = Authentic Force (AUT, sacred, 满级 11)
 *   1714xxx = Grand Authentic 豪华符文 (sacred, 满级 11)
 *   s9 ItemConstants 当前无 isArcaneForce/isAuthenticForce（grep 0 命中），故判定集中在本类，
 *   不污染 Constants，避免下游误用 197 老端口径（1714 不在 197 isAuthenticForce 内）。
 */
package org.gms.config;

/**
 * ARC/AUT 符文成长费用工具（EXP + 金币），静态无状态。
 *
 * <p>所有方法对未知号段返回 0（对应 EquipSymbol.tms282MesoCost 的 {@code else return 0}），
 * 调用方需先以 {@link #isArcaneForce(int)} / {@link #isAuthenticForce(int)} 判定号段。</p>
 */
public final class ArcaneForceConfig {

    private ArcaneForceConfig() { }

    /** ARC 符文满级（EquipSymbol.canLevelUp :93-96，非 sacred 分支 level<20）。 */
    public static final int ARC_MAX_LEVEL = 20;
    /** AUT/Grand 符文满级（EquipSymbol.canLevelUp :93-96，sacred 分支 level<11）。 */
    public static final int AUT_MAX_LEVEL = 11;

    // ========================================================================
    // 号段判定
    // ========================================================================

    /** 1712000-1712999（实际 1712000-06）= Arcane Force。等价 EquipSymbol:79 的 itemId/1000==1712。 */
    public static boolean isArcaneForce(int itemId) {
        return itemId / 1000 == 1712;
    }

    /**
     * 1713xxx (Authentic) + 1714xxx (Grand Authentic) = sacred 阵营。
     * 注意覆盖 1714（197 ItemConstants.isAuthenticForce 只判 1713，本类按 282 权威修正是 1713+1714）。
     */
    public static boolean isAuthenticForce(int itemId) {
        int prefix = itemId / 1000;
        return prefix == 1713 || prefix == 1714;
    }

    /** sacred 判定（EquipSymbol.isSacred 字段语义）：1713/1714 属 sacred，EXP 用 9l²+20l。 */
    public static boolean isSacred(int itemId) {
        return isAuthenticForce(itemId);
    }

    // ========================================================================
    // EXP 成长消耗
    // ========================================================================

    /**
     * 升下一级所需 EXP —— 逐字移植 EquipSymbol.getGrowthCost()（:36-39）。
     *
     * <pre>{@code
     * int level = getLevel();
     * return isSacred() ? 9*level*level + 20*level : level*level + 11;
     * }</pre>
     *
     * @param itemId 符文道具 ID（决定 sacred/arcane 公式）
     * @param level  当前等级（升下一级）；0 返回 arcane 的 11、sacred 的 0，属公式自然结果
     * @return 所需 EXP
     */
    public static int getGrowthCost(int itemId, int level) {
        return isSacred(itemId) ? 9 * level * level + 20 * level : level * level + 11;
    }

    // ========================================================================
    // 金币成长消耗 —— 282 权威表，逐字移植 EquipSymbol.tms282MesoCost（:64-84）
    // ========================================================================

    /**
     * 升下一级所需金币（TMS 282 客户端静态表逆向还原，权威）。
     *
     * <pre>{@code
     * base/perLevel:
     *   1712001-1712006 : base=80_000+(id-1712001)*20_000 ; perLevel=+1_000
     *   1713000-1713005 : base=1_320_000+(id-1713000)*180_000 ; perLevel=-60_000
     *   1714000/1714001 : base=3_980_000/4_880_000 ; perLevel=-60_000
     * growth = arcane ? l*l+11 : 9l*l+20l ; unit = arcane ? 10_000 : 100_000
     * cost   = max(0, floor(growth*(base+l*perLevel)/unit)*unit)
     * }</pre>
     *
     * <p>1714000 lv1/5/11 验算 = 113,600,000 / 1,196,000,000 / 4,345,800,000；
     * 1714001 = 139,700,000 / 1,488,500,000 / 5,523,900,000（PLAN 附录 C 表）。</p>
     *
     * @param itemId 符文道具 ID；未知号段返回 0（等价原版 else return 0）
     * @param level  当前等级（升下一级）
     * @return 金币；已向下取整到 unit（ARC 1 万 / AUT 10 万）
     */
    public static long getMesoCost(int itemId, int level) {
        long base;
        long perLevel;
        if (itemId >= 1712001 && itemId <= 1712006) {
            base = 80_000L + (itemId - 1712001) * 20_000L;
            perLevel = 1_000L;
        } else if (itemId >= 1713000 && itemId <= 1713005) {
            base = 1_320_000L + (itemId - 1713000) * 180_000L;
            perLevel = -60_000L;
        } else if (itemId == 1714000 || itemId == 1714001) {
            base = itemId == 1714000 ? 3_980_000L : 4_880_000L;
            perLevel = -60_000L;
        } else {
            return 0;
        }
        boolean arcane = itemId / 1000 == 1712;
        long growth = arcane ? (long) level * level + 11 : 9L * level * level + 20L * level;
        long unit = arcane ? 10_000L : 100_000L;
        long cost = growth * (base + level * perLevel);
        return Math.max(0, cost / unit * unit);
    }

    // ========================================================================
    // 语义别名（供调用方标注系统语义；实现与权威方法完全一致，零成本转发）
    // ========================================================================

    /** ARC 升级金币（转发 getMesoCost；未知/非 ARC 号段返回 0）。 */
    public static long getArcUplevelNeedMeso(int level, int itemId) {
        return isArcaneForce(itemId) ? getMesoCost(itemId, level) : 0L;
    }

    /** AUT/Grand 升级金币（转发 getMesoCost；未知/非 AUT 号段返回 0）。 */
    public static long getAutUplevelNeedMeso(int level, int itemId) {
        return isAuthenticForce(itemId) ? getMesoCost(itemId, level) : 0L;
    }

    /** ARC 升级 EXP（固定 1712 号段语义，转 getGrowthCost）。 */
    public static int getArcUplevelNeedExp(int level) {
        return getGrowthCost(1712000, level);
    }

    /** AUT/Grand 升级 EXP（固定 sacred 号段语义，转 getGrowthCost）。 */
    public static int getAutUplevelNeedExp(int level) {
        return getGrowthCost(1713000, level);
    }
}
