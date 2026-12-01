package org.gms.service.mesomarket;

import org.gms.config.GameConfig;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.concurrent.atomic.AtomicReference;

/**
 * 金币市场配置（照搬 282 jar {@code net.swordie.ms.world.tms282.mesomarket.MesoMarketConfig}）。
 *
 * <p><b>字节码依据（javap 逐行）</b>：
 * <ul>
 *   <li>字段清单：{@code MesoMarketConfig.javap.txt:3-19} —— enabled/taxRate/dailyOrderLimit/
 *       maxOpenOrdersPerAccount/minPrice/maxPrice/minCount/maxCount/listDepth，与 282 record 完全一致。</li>
 *   <li>282 默认常量：{@code MesoMarketConfig.javap.txt:404-419} —— DEFAULT = (true, 10, 100, 10,
 *       1, 100000000, 1, 1000000, 10)。<b>本端口径不同</b>：enabled 默认 {@code false}（用户拍板：
 *       「避免未配置就开放」），其余数值照搬 282；taxRate=10 表示 10%，见税公式。</li>
 *   <li>配置校验：{@code MesoMarketConfig.javap.txt:263-303} —— taxRate∈[0,100]、minPrice≥1、
 *       maxPrice≥minPrice、minCount≥1、maxCount≥minCount、maxCount≤2147483647，
 *       否则 282 抛 IllegalArgumentException；本端改为 WARN 日志 + 保持旧值，避免热更错误值把市场打崩。</li>
 *   <li>税公式：{@code MesoMarketConfig.javap.txt:310-329} —— tax(m) = (m/100)*rate
 *       + (m%100)*rate/100，整数向上取整语义；完全照搬，避免税差。</li>
 * </ul>
 *
 * <p><b>热更口径</b>：282 从 {@code tms282.mesoMarket.config} JSON 文件读（:58-67 defaultPath / :101-106 reload）。
 * 本端改用 {@link GameConfig} 的 server 域键值（随管理后台热更自动生效，ConfigService.update 触发），
 * 每次 {@link #get()} 实时读一次，配置键 {@code meso_market_*}。
 * 全部键缺失时返回 {@link #SAFE_DEFAULTS}（enabled=false，市场关闭，零风险）。
 */
public final class MesoMarketConfig {

    /** 日志：配置错误走 WARN，热更生效走 INFO，上线可观测。 */
    private static final Logger log = LoggerFactory.getLogger(MesoMarketConfig.class);

    /**
     * 安全默认值（用户拍板口径）：enabled=false（未配置绝不开放，零回归），
     * 其余数值照搬 282 DEFAULT（MesoMarketConfig.javap.txt:404-419）。
     */
    public static final MesoMarketConfig SAFE_DEFAULTS =
            new MesoMarketConfig(false, 10, 100, 10, 1L, 100_000_000L, 1L, 1_000_000L, 10);

    /** 当前配置快照（原子引用，热更无锁读）。 */
    private static final AtomicReference<MesoMarketConfig> CURRENT = new AtomicReference<>(SAFE_DEFAULTS);

    // 282 record 的 9 个字段（MesoMarketConfig.javap.txt:3-19），逐字段对应。
    private final boolean enabled;
    private final int taxRate;
    private final int dailyOrderLimit;
    private final int maxOpenOrdersPerAccount;
    private final long minPrice;
    private final long maxPrice;
    private final long minCount;
    private final long maxCount;
    private final int listDepth;

    public MesoMarketConfig(boolean enabled, int taxRate, int dailyOrderLimit, int maxOpenOrdersPerAccount,
                            long minPrice, long maxPrice, long minCount, long maxCount, int listDepth) {
        this.enabled = enabled;
        this.taxRate = taxRate;
        this.dailyOrderLimit = dailyOrderLimit;
        this.maxOpenOrdersPerAccount = maxOpenOrdersPerAccount;
        this.minPrice = minPrice;
        this.maxPrice = maxPrice;
        this.minCount = minCount;
        this.maxCount = maxCount;
        this.listDepth = listDepth;
    }

    /** 读当前配置：server 域热更键齐全时重建快照；异常/非法值保持 SAFE_DEFAULTS 或旧值。 */
    public static MesoMarketConfig get() {
        try {
            boolean enabled = GameConfig.getServerBoolean("meso_market_enabled", false);
            int taxRate = GameConfig.getServerInt("meso_market_tax_rate");
            int dailyOrderLimit = GameConfig.getServerInt("meso_market_daily_order_limit");
            int maxOpenOrders = GameConfig.getServerInt("meso_market_max_open_orders");
            long minPrice = GameConfig.getServerLong("meso_market_min_price");
            long maxPrice = GameConfig.getServerLong("meso_market_max_price");
            long minCount = GameConfig.getServerLong("meso_market_min_count");
            long maxCount = GameConfig.getServerLong("meso_market_max_count");
            int listDepth = GameConfig.getServerInt("meso_market_list_depth");

            // 全部配置键缺失（server 域没有 meso_market_*）= 未配置 = 直接返回安全默认值。
            if (!enabled && taxRate == 0 && dailyOrderLimit == 0 && maxOpenOrders == 0
                    && minPrice == 0 && maxPrice == 0 && minCount == 0 && maxCount == 0 && listDepth == 0) {
                return CURRENT.get();
            }

            // 缺失的单项回落到 SAFE_DEFAULTS（282 parse 的 has()/else DEFAULT 语义：:158-288）。
            MesoMarketConfig d = SAFE_DEFAULTS;
            MesoMarketConfig next = new MesoMarketConfig(
                    enabled,
                    taxRate != 0 ? taxRate : d.taxRate,
                    dailyOrderLimit != 0 ? dailyOrderLimit : d.dailyOrderLimit,
                    maxOpenOrders != 0 ? maxOpenOrders : d.maxOpenOrdersPerAccount,
                    minPrice != 0 ? minPrice : d.minPrice,
                    maxPrice != 0 ? maxPrice : d.maxPrice,
                    minCount != 0 ? minCount : d.minCount,
                    maxCount != 0 ? maxCount : d.maxCount,
                    listDepth != 0 ? listDepth : d.listDepth);

            if (!next.valid()) {
                log.warn("[金币市场] 配置非法，忽略本次热更保持旧值：{}", next);
                return CURRENT.get();
            }
            CURRENT.set(next);
            return next;
        } catch (Exception e) {
            // 配置读取异常绝不把市场打成不可用，保持旧值（默认 SAFE_DEFAULTS 关闭）。
            log.warn("[金币市场] 配置读取异常，保持旧值：{}", e.toString());
            return CURRENT.get();
        }
    }

    /** 显式热更入口（282 reload() 的对应物），供管理后台/命令行调用；返回最新生效配置。 */
    public static MesoMarketConfig reload() {
        MesoMarketConfig before = CURRENT.get();
        MesoMarketConfig after = get();
        log.info("[金币市场] 配置热更：enabled {} → {} taxRate={} dailyLimit={} maxOrders={} "
                        + "price=[{},{}] count=[{},{}] listDepth={}",
                before.enabled, after.enabled, after.taxRate, after.dailyOrderLimit,
                after.maxOpenOrdersPerAccount, after.minPrice, after.maxPrice,
                after.minCount, after.maxCount, after.listDepth);
        return after;
    }

    /** 282 parse 的字段合法性校验（MesoMarketConfig.javap.txt:263-303），本端改 WARN 不抛异常。 */
    private boolean valid() {
        return taxRate >= 0 && taxRate <= 100
                && minPrice >= 1 && maxPrice >= minPrice
                && minCount >= 1 && maxCount >= minCount && maxCount <= Integer.MAX_VALUE;
    }

    /**
     * 税额计算，逐字照搬 282（MesoMarketConfig.javap.txt:310-329）：
     * {@code (gross/100)*taxRate + (gross%100)*taxRate/100}。
     */
    public long tax(long gross) {
        return (gross / 100L) * taxRate + (gross % 100L) * taxRate / 100L;
    }

    // 访问器：与 282 record 的 enabled()/taxRate()/... 一一对应。
    public boolean enabled() { return enabled; }
    public int taxRate() { return taxRate; }
    public int dailyOrderLimit() { return dailyOrderLimit; }
    public int maxOpenOrdersPerAccount() { return maxOpenOrdersPerAccount; }
    public long minPrice() { return minPrice; }
    public long maxPrice() { return maxPrice; }
    public long minCount() { return minCount; }
    public long maxCount() { return maxCount; }
    public int listDepth() { return listDepth; }

    @Override
    public String toString() {
        return "MesoMarketConfig{enabled=" + enabled + ", taxRate=" + taxRate
                + ", dailyOrderLimit=" + dailyOrderLimit + ", maxOpenOrders=" + maxOpenOrdersPerAccount
                + ", minPrice=" + minPrice + ", maxPrice=" + maxPrice
                + ", minCount=" + minCount + ", maxCount=" + maxCount
                + ", listDepth=" + listDepth + '}';
    }
}
