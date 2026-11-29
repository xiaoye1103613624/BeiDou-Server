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
    MAD_R("madR", StackRule.ADDITIVE, "魔法力%", 0),
    // ---- 1B：0x175 尾部属性接真（2026-11-28）。 ----
    // 有 option id 的真实潜能来源：incAsrR / incRewardProp / incMesoProp / ignoreDAMr。
    // 无 option id 的（buffTime/stance/元素抗）不在此列——不臆造属性。
    /** 异常状态抗性%（潜能 incAsrR）。结算见 MobSkill.applyEffect / Character.giveDebuff。 */
    ASR_R("asrR", StackRule.ADDITIVE_CAP, "状态异常抗性", 100),
    /** 物理/魔法伤害减免%（潜能 ignoreDAMr）。结算见 TakeDamageHandler。 */
    DAMAGE_REDUCE("damageReduce", StackRule.ADDITIVE_CAP, "伤害减免", 100),
    /** 道具掉落率%（潜能 incRewardProp）。 */
    ITEM_DROP("itemDrop", StackRule.ADDITIVE, "道具掉落率", 0),
    /** 金币获取率%（潜能 incMesoProp）。 */
    MESO_DROP("mesoDrop", StackRule.ADDITIVE, "金币获取率", 0),
    /** Buff 持续时间%（潜能 reduceCooltime 语义近似，当前无独立来源，默认 0）。 */
    BUFF_TIME("buffTime", StackRule.ADDITIVE, "增益持续时间", 0),
    // ---- 2026-11-29 0x175 尾部扩展 13 字段（元素抗4/格挡1/逐病种8），顺序与客户端强一致 ----
    FIRE_RESIST("fireResist", StackRule.ADDITIVE_CAP, "火焰抗性", 100),
    ICE_RESIST("iceResist", StackRule.ADDITIVE_CAP, "冰冷抗性", 100),
    LIGHTNING_RESIST("lightningResist", StackRule.ADDITIVE_CAP, "闪电抗性", 100),
    HOLY_RESIST("holyResist", StackRule.ADDITIVE_CAP, "神圣抗性", 100),
    BLOCK_RATE("blockRate", StackRule.ADDITIVE_CAP, "格挡率", 100),
    POISON_RESIST("poisonResist", StackRule.ADDITIVE_CAP, "避免中毒", 100),
    BLIND_RESIST("blindResist", StackRule.ADDITIVE_CAP, "避免致盲", 100),
    STUN_RESIST("stunResist", StackRule.ADDITIVE_CAP, "避免晕眩", 100),
    CURSE_RESIST("curseResist", StackRule.ADDITIVE_CAP, "诅咒减免", 100),
    BLEED_RESIST("bleedResist", StackRule.ADDITIVE_CAP, "避免流血", 100),
    IGNITE_RESIST("igniteResist", StackRule.ADDITIVE_CAP, "避免点燃", 100),
    SLOW_RESIST("slowResist", StackRule.ADDITIVE_CAP, "避免冰缓", 100),
    SHOCK_RESIST("shockResist", StackRule.ADDITIVE_CAP, "避免感电", 100),
    /** 2026-11-29：额外伤害（固定值，天赋+套装+潜能总和）。ADDITIVE累加、cap=0不限，
     *  绝不进 clamp/buildExtras（否则被夹成0），Resolver 直出 getOrDefault。 */
    EXTRA_DAMAGE("extraDamage", StackRule.ADDITIVE, "额外伤害", 0);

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
