package org.gms.combat.stat;

import lombok.Getter;

/**
 * 高版本战斗属性类型（移植自 xy 分支 + 对齐《伤害设计的简单逻辑.md》）。
 *
 * <p>每种属性自带叠加规则：
 * <ul>
 *   <li>ADDITIVE — 同类相加后一次乘算（伤害%、Boss%、暴伤、攻击%）</li>
 *   <li>MULTIPLICATIVE — 各来源独立 (1+v/100) 连乘（最终伤害%）</li>
 *   <li>MULTIPLICATIVE_IGNORE — 各来源豁免连乘 100-100×Π(1-v/100)（无视防御，官方规则）</li>
 *   <li>ADDITIVE_CAP — 相加后 clamp 到 cap（暴击率）</li>
 * </ul>
 * 属性驱动原则：没有来源就不产生 Modifier，公式层无需为不存在的属性写死分支。
 */
@Getter
public enum CombatStatType {
    DAM_R("damR", StackRule.ADDITIVE, "伤害", 0),
    BOSS_DAM_R("bdR", StackRule.ADDITIVE, "攻击首领怪物时的伤害", 0),
    NORMAL_DAM_R("nbdR", StackRule.ADDITIVE, "对普通怪物的伤害", 0),
    FINAL_DAM_R("fdR", StackRule.MULTIPLICATIVE, "最终伤害", 0),
    IGNORE_PDR("ignoreMobpdpR", StackRule.MULTIPLICATIVE_IGNORE, "无视怪物防御率", 100),
    IGNORE_MDR("ignoreMobmdR", StackRule.MULTIPLICATIVE_IGNORE, "无视怪物魔法防御率", 100),
    CRIT_RATE("cr", StackRule.ADDITIVE_CAP, "暴击率", 100),
    CRIT_DAM("cd", StackRule.ADDITIVE, "暴击伤害", 0),
    /** 潜能/星岩 incPADr — 客户端伤害不含此项，服务端在校验上限时乘回 */
    PAD_R("padR", StackRule.ADDITIVE, "攻击力%", 0),
    /** 潜能/星岩 incMADr */
    MAD_R("madR", StackRule.ADDITIVE, "魔法力%", 0);

    public enum StackRule {
        ADDITIVE,
        MULTIPLICATIVE,
        MULTIPLICATIVE_IGNORE,
        ADDITIVE_CAP
    }

    private final String key;
    private final StackRule stackRule;
    private final String label;
    private final int defaultCap;

    CombatStatType(String key, StackRule stackRule, String label, int defaultCap) {
        this.key = key;
        this.stackRule = stackRule;
        this.label = label;
        this.defaultCap = defaultCap;
    }

    public static CombatStatType fromKey(String key) {
        if (key == null) {
            return null;
        }
        for (CombatStatType t : values()) {
            if (t.key.equals(key)) {
                return t;
            }
        }
        return null;
    }
}
