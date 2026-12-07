/*
 * EnhanceConfig — 强化族（魔方 / 金锤 / 印章 / 石净化等）服务端概率配置中心。
 *
 * 重要声明：下列数值全部参考 Nexon 官方公示（公开概率），**不是 192 私服实测值**。
 * 192 客户端二进制加壳（ida-192.md），原生概率/偏移不可静态取证；故本表为可单点修改的
 * 自造协议配置（D3=A 接受）。任何数值调整只需改本文件一处，禁止散落到 handler 硬编码。
 *
 * 字段口径与 docs/features/ui004-enhancement-ui-port-2026-11/CONTRACT.md §服务端概率配置一致：
 *  - CUBE_TIER_UP_* : 魔方 tier-up 概率，三个元素依次为 R→E / E→U / U→L。
 *  - ESCAPE_*       : 逃逸选项概率（第 2/3 行可能同级，而不是低一级）。
 *  - HAMMER_*       : 金锤成功率（白金锤必成功）。
 */
package org.gms.net.server.channel.handlers;

/**
 * 强化族概率配置（静态常量，可单点改）。
 *
 * <p>参考 Nexon 公示，非 192 私服实测值；按 CONTRACT.md 要求集中管理。</p>
 */
public final class EnhanceConfig {

    private EnhanceConfig() {
        // 纯配置类，禁止实例化。
    }

    // -------------------------------------------------------------------------
    // 魔方 tier-up 概率：下标 0=R→E, 1=E→U, 2=U→L。
    // 红魔方 6% / 1.8% / 0.3%；黑魔方 15% / 3.5% / 1.4%；
    // 附加魔方 4.7619% / 1.9608% / 0.4975%（CONTRACT.md §73-75）。
    // -------------------------------------------------------------------------
    /** 红魔方 tier-up：Rare→Epic 6%，Epic→Unique 1.8%，Unique→Legendary 0.3%。 */
    public static final double[] CUBE_TIER_UP_RED = {0.06, 0.018, 0.003};
    /** 黑魔方 tier-up：15% / 3.5% / 1.4%。 */
    public static final double[] CUBE_TIER_UP_BLACK = {0.15, 0.035, 0.014};
    /** 附加魔方 tier-up：4.7619% / 1.9608% / 0.4975%。 */
    public static final double[] CUBE_TIER_UP_ADDITIONAL = {0.047619, 0.019608, 0.004975};

    // -------------------------------------------------------------------------
    // 逃逸选项概率：潜能第 2/3 行按装备等级“跳同级”的概率（CONTRACT.md §76）。
    // rare 10% / epic 20% / unique 5% / legendary 3%。
    // -------------------------------------------------------------------------
    /** 逃逸选项：Rare 等级 10%。 */
    public static final double ESCAPE_RATE_RARE = 0.10;
    /** 逃逸选项：Epic 等级 20%。 */
    public static final double ESCAPE_RATE_EPIC = 0.20;
    /** 逃逸选项：Unique 等级 5%。 */
    public static final double ESCAPE_RATE_UNIQUE = 0.05;
    /** 逃逸选项：Legendary 等级 3%。 */
    public static final double ESCAPE_RATE_LEGENDARY = 0.03;

    // -------------------------------------------------------------------------
    // 金锤成功率（CONTRACT.md §78）：金锤 70% 成功（+1 升级槽，最多 2 次）；
    // 白金锤 100% 成功。0=失败，1=成功。
    // -------------------------------------------------------------------------
    /** 金锤成功率 70%（参考 Nexon 公示，非 192 实测，可单点改）。 */
    public static final double HAMMER_SUCCESS_GOLD = 0.7;
    /** 白金锤成功率 100%（参考 Nexon 公示，非 192 实测，可单点改）。 */
    public static final double HAMMER_SUCCESS_WHITE = 1.0;

    // -------------------------------------------------------------------------
    // 占位实现阈值：上述功能在 192 客户端原生概率不可取证，统一占位成功（result=1）。
    // TODO(192)：待拿到 192 概率表后替换为真实概率（CONTRACT.md §73 允许显式预留）。
    // -------------------------------------------------------------------------
    /** 占位实现（石净化/炼金/协同/罐/MasterPiece/Soul）的统一成功结果码：1=成功。 */
    public static final byte PLACEHOLDER_RESULT_SUCCESS = 1;

    // -------------------------------------------------------------------------
    // 潜能行随机口径与逃逸档位阈值（全部集中，禁止在 handler 散落硬编码）。
    // -------------------------------------------------------------------------
    /** 潜能行随机上界：沿用 CashOperationHandler 0x40 的 1..50 口径。 */
    public static final int POTENTIAL_RANDOM_BOUND = 50;
    /** 白金/惊人魔方“拉满”的潜能行值（B..SS 上限，取池内最大值）。 */
    public static final int POTENTIAL_MAX = 50;
    /** 逃逸档位阈值：装备等级 >=LEGENDARY_LEVEL 用 legendary 逃逸率。 */
    public static final int ESCAPE_TIER_LEGENDARY_LEVEL = 200;
    /** 逃逸档位阈值：装备等级 >=UNIQUE_LEVEL 用 unique 逃逸率。 */
    public static final int ESCAPE_TIER_UNIQUE_LEVEL = 150;
    /** 逃逸档位阈值：装备等级 >=EPIC_LEVEL 用 epic 逃逸率；低于用 rare。 */
    public static final int ESCAPE_TIER_EPIC_LEVEL = 100;

    // [2026-12-07] 197 完整逐档 roll 开关：true=按道具 flag 逐级 ±1/上限钳制/等级下降；
    // false=回退旧简化模型(max(tierUp)一次性跳级)。改一处即可回滚，避免爆炸半径不可控。
    public static final boolean FULL_POTENTIAL_ROLL = true;
}
