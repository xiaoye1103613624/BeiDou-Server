package org.gms.combat.stat;

import org.gms.server.life.MonsterStats;

import java.util.List;

/**
 * 不可变战斗属性快照，由 {@link CombatStatResolver} 产出。
 * 公式层只读本对象，不感知任何来源。
 */
public final class CombatStatProfile {
    public static final CombatStatProfile EMPTY = new CombatStatProfile(0, 0, 0, List.of(), 0, 0, 0, 0, 1.0, 0, 0);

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

    public CombatStatProfile(int damR, int bossDamR, int normalDamR, List<Integer> finalDamageSources,
                             int ignorePDR, int ignoreMDR, int critRate, int critDam, double finalDamageMultiplier) {
        this(damR, bossDamR, normalDamR, finalDamageSources, ignorePDR, ignoreMDR, critRate, critDam,
                finalDamageMultiplier, 0, 0);
    }

    public CombatStatProfile(int damR, int bossDamR, int normalDamR, List<Integer> finalDamageSources,
                             int ignorePDR, int ignoreMDR, int critRate, int critDam, double finalDamageMultiplier,
                             int padR, int madR) {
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
                && finalDamageMultiplier == 1.0 && padR == 0 && madR == 0);
    }
}
