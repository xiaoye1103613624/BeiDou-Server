package org.gms.combat.stat;

import org.gms.server.life.MonsterStats;

import java.util.List;

/**
 * 不可变战斗属性快照，由 {@link CombatStatResolver} 产出。
 * 公式层只读本对象，不感知任何来源。
 */
public final class CombatStatProfile {
    public static final CombatStatProfile EMPTY = new CombatStatProfile(0, 0, 0, List.of(), 0, 0, 0, 0, 1.0, 0, 0);

    /** 1B：0x175 尾部属性（异常抗性/减伤/掉落/金币/Buff持续），无来源时为 0。 */
    public static final CombatStatProfile EMPTY_V2 = new CombatStatProfile(
            0, 0, 0, List.of(), 0, 0, 0, 0, 1.0, 0, 0, 0, 0, 0, 0, 0);

    public final int damR;
    public final int bossDamR;
    public final int normalDamR;
    public final List<Integer> finalDamageSources;
    public final int ignorePDR;
    public final int ignoreMDR;
    public final int critRate;
    public final int critDam;
    public final double finalDamageMultiplier;
    /** 潜能攻击%（incPADr 合计）；叠在客户端已算伤害之上 */
    public final int padR;
    /** 潜能魔法%（incMADr 合计） */
    public final int madR;
    /** 1B：异常状态抗性%（潜能 incAsrR）。 */
    public final int asrR;
    /** 1B：伤害减免%（潜能 ignoreDAMr）。 */
    public final int damageReduce;
    /** 1B：道具掉落率%（潜能 incRewardProp）。 */
    public final int itemDropProp;
    /** 1B：金币获取率%（潜能 incMesoProp）。 */
    public final int mesoDropProp;
    /** 1B：Buff 持续时间%（当前无独立来源，默认 0）。 */
    public final int buffTimeR;

    /** 2026-11-29：0x175 尾部扩展 13 字段（元素抗4/格挡1/逐病种8）。
     *  索引顺序见 PLAN.md「0x175 尾部扩展字段序」（两端强一致），无来源为 0。 */
    public final int[] extras;

    /** extras 固定长度 = 13。 */
    public static final int EXTRAS_LEN = 13;

    /** 2026-11-29：额外伤害（固定值，天赋+套装+潜能总和），每次攻击命中追加一段真伤害。 */
    public final int extraDamage;

    public CombatStatProfile(int damR, int bossDamR, int normalDamR, List<Integer> finalDamageSources,
                             int ignorePDR, int ignoreMDR, int critRate, int critDam, double finalDamageMultiplier) {
        this(damR, bossDamR, normalDamR, finalDamageSources, ignorePDR, ignoreMDR, critRate, critDam,
                finalDamageMultiplier, 0, 0);
    }

    public CombatStatProfile(int damR, int bossDamR, int normalDamR, List<Integer> finalDamageSources,
                             int ignorePDR, int ignoreMDR, int critRate, int critDam, double finalDamageMultiplier,
                             int padR, int madR) {
        this(damR, bossDamR, normalDamR, finalDamageSources, ignorePDR, ignoreMDR, critRate, critDam,
                finalDamageMultiplier, padR, madR, 0, 0, 0, 0, 0);
    }

    /** 1B 完整构造器：含 0x175 尾部 5 项真实属性。 */
    public CombatStatProfile(int damR, int bossDamR, int normalDamR, List<Integer> finalDamageSources,
                             int ignorePDR, int ignoreMDR, int critRate, int critDam, double finalDamageMultiplier,
                             int padR, int madR, int asrR, int damageReduce,
                             int itemDropProp, int mesoDropProp, int buffTimeR) {
        this.damR = damR;
        this.bossDamR = bossDamR;
        this.normalDamR = normalDamR;
        this.finalDamageSources = finalDamageSources == null ? List.of() : List.copyOf(finalDamageSources);
        this.ignorePDR = ignorePDR;
        this.ignoreMDR = ignoreMDR;
        this.critRate = critRate;
        this.critDam = critDam;
        this.finalDamageMultiplier = finalDamageMultiplier;
        this.padR = padR;
        this.madR = madR;
        this.asrR = asrR;
        this.damageReduce = damageReduce;
        this.itemDropProp = itemDropProp;
        this.mesoDropProp = mesoDropProp;
        this.buffTimeR = buffTimeR;
        this.extras = new int[EXTRAS_LEN];  // 默认全 0，兼容旧构造器
        this.extraDamage = 0;  // 旧构造器兼容：无额外伤害来源
    }

    /** 2026-11-29：带 0x175 尾部扩展 13 字段的构造器（兼容旧调用，extraDamage 默认0）。 */
    public CombatStatProfile(int damR, int bossDamR, int normalDamR, List<Integer> finalDamageSources,
                             int ignorePDR, int ignoreMDR, int critRate, int critDam, double finalDamageMultiplier,
                             int padR, int madR, int asrR, int damageReduce,
                             int itemDropProp, int mesoDropProp, int buffTimeR, int[] extras) {
        this(damR, bossDamR, normalDamR, finalDamageSources, ignorePDR, ignoreMDR, critRate, critDam,
                finalDamageMultiplier, padR, madR, asrR, damageReduce, itemDropProp, mesoDropProp, buffTimeR,
                extras, 0);
    }

    /** 2026-11-29：全参构造器（18参，含额外伤害固定值）。
     *  final 字段 extraDamage 只在此构造器赋一次，故不委托16参构造器，改为完整展开赋值。 */
    public CombatStatProfile(int damR, int bossDamR, int normalDamR, List<Integer> finalDamageSources,
                             int ignorePDR, int ignoreMDR, int critRate, int critDam, double finalDamageMultiplier,
                             int padR, int madR, int asrR, int damageReduce,
                             int itemDropProp, int mesoDropProp, int buffTimeR, int[] extras, int extraDamage) {
        this.damR = damR;
        this.bossDamR = bossDamR;
        this.normalDamR = normalDamR;
        this.finalDamageSources = finalDamageSources == null ? List.of() : List.copyOf(finalDamageSources);
        this.ignorePDR = ignorePDR;
        this.ignoreMDR = ignoreMDR;
        this.critRate = critRate;
        this.critDam = critDam;
        this.finalDamageMultiplier = finalDamageMultiplier;
        this.padR = padR;
        this.madR = madR;
        this.asrR = asrR;
        this.damageReduce = damageReduce;
        this.itemDropProp = itemDropProp;
        this.mesoDropProp = mesoDropProp;
        this.buffTimeR = buffTimeR;
        this.extras = new int[EXTRAS_LEN];
        if (extras != null && extras.length == EXTRAS_LEN) {
            System.arraycopy(extras, 0, this.extras, 0, EXTRAS_LEN);
        }
        this.extraDamage = Math.max(0, extraDamage);
    }

    /** 伤害减免乘区：damage × (1 - damageReduce/100)，clamp 到 [0,1]。 */
    public double damageReduceMultiplier() {
        int r = Math.max(0, Math.min(100, damageReduce));
        return 1.0 - r / 100.0;
    }

    /** 打 Boss 计 bossDamR，否则计 normalDamR（damR 始终计入）。 */
    public int effectiveDamR(MonsterStats mob) {
        int total = damR;
        if (mob != null && mob.isBoss()) {
            total += bossDamR;
        } else {
            total += normalDamR;
        }
        return total;
    }

    /** 伤害%加法池倍率。 */
    public double damagePercentMultiplier(MonsterStats mob) {
        int total = effectiveDamR(mob);
        if (total == 0) {
            return 1.0;
        }
        return 1.0 + total / 100.0;
    }

    /** 物理/魔法攻击力%（潜能 incPADr / incMADr），客户端伤害未含此项。 */
    public double attackPercentMultiplier(boolean magicAttack) {
        int r = magicAttack ? madR : padR;
        if (r == 0) {
            return 1.0;
        }
        return 1.0 + r / 100.0;
    }

    /** 最终伤害%各来源独立连乘。 */
    public static double computeFinalDamageMultiplier(List<Integer> sources) {
        double mul = 1.0;
        if (sources == null) {
            return mul;
        }
        for (int v : sources) {
            if (v != 0) {
                mul *= (1.0 + v / 100.0);
            }
        }
        return mul;
    }

    public boolean isEmpty() {
        return this == EMPTY
                || (damR == 0 && bossDamR == 0 && normalDamR == 0 && finalDamageSources.isEmpty()
                && ignorePDR == 0 && ignoreMDR == 0 && critRate == 0 && critDam == 0
                && finalDamageMultiplier == 1.0 && padR == 0 && madR == 0
                && asrR == 0 && damageReduce == 0 && itemDropProp == 0 && mesoDropProp == 0 && buffTimeR == 0
                && extraDamage == 0);
    }
}
