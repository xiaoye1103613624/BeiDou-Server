package org.gms.combat.damage;

import org.gms.combat.stat.CombatStatProfile;
import org.gms.server.life.MonsterStats;
import org.gms.util.Randomizer;

/**
 * 伤害乘区计算器。官方 Wiki 乘区顺序中，攻击%/伤害%/最终伤害%/防御/暴击由本类负责；
 * 武器常数、属性倍率、技能倍率、熟练度等由客户端基础公式（Mob.cpp）计算，服务端不重复。
 */
public final class DamageCalculator {
    private DamageCalculator() {}

    /**
     * 客户端上报伤害的校验上限：只补客户端未算的乘区（attack% / damage% / fd% / 无视防御差额）。
     * 这样开 fdR/bossR 的玩家不会被误判为外挂。
     */
    public static long applyCombatProfile(long baseDamage, CombatStatProfile profile, MonsterStats mob,
                                          boolean magicAttack) {
        if (baseDamage <= 0 || profile == null || profile.isEmpty()) {
            return baseDamage;
        }
        double dmg = baseDamage;
        dmg *= profile.attackPercentMultiplier(magicAttack);
        dmg *= profile.damagePercentMultiplier(mob);
        dmg *= profile.finalDamageMultiplier;
        if (magicAttack) {
            dmg *= DefenseCalculator.magicCorrection(profile, mob);
        } else {
            dmg *= DefenseCalculator.physicalCorrection(profile, mob);
        }
        return Math.max(1L, Math.round(dmg));
    }

    public static long applyCombatProfile(long baseDamage, CombatStatProfile profile, MonsterStats mob) {
        return applyCombatProfile(baseDamage, profile, mob, false);
    }

    /** 服务端重算路径（预留，供将来全服务端重算开关）：damR × 完整防御 × fdR × 暴击。 */
    public static long applyServerDamage(long baseDamage, CombatStatProfile profile, MonsterStats mob,
                                         boolean magicAttack, boolean rollCrit) {
        if (baseDamage <= 0 || profile == null || profile.isEmpty()) {
            return baseDamage;
        }
        double dmg = baseDamage;
        dmg *= profile.attackPercentMultiplier(magicAttack);
        dmg *= profile.damagePercentMultiplier(mob);
        if (mob != null) {
            if (magicAttack) {
                dmg *= DefenseCalculator.defenseMultiplier(mob.getMdr(), profile.ignoreMDR);
            } else {
                dmg *= DefenseCalculator.defenseMultiplier(mob.getPdr(), profile.ignorePDR);
            }
        }
        dmg *= profile.finalDamageMultiplier;
        if (rollCrit && shouldCrit(profile)) {
            dmg *= critMultiplier(profile);
        }
        return Math.max(1L, Math.round(dmg));
    }

    public static boolean shouldCrit(CombatStatProfile profile) {
        if (profile == null || profile.critRate <= 0) {
            return false;
        }
        return Randomizer.nextInt(100) < profile.critRate;
    }

    /** 官方暴击倍率区间：系数 = 1 + (20~50 + 面板暴伤%)/100，区间内随机（重算路径用中点）。 */
    public static double critMultiplier(CombatStatProfile profile) {
        int cd = profile == null ? 0 : Math.max(0, profile.critDam);
        double cdRate = cd / 100.0;
        // 区间 [1.2+cd, 1.5+cd]，重算路径取中点 1.35+cd；真机随机由客户端 next_damage 完成。
        return 1.35 + cdRate;
    }

    /** 反作弊上限用的暴击倍率：取区间上界 1.5+cd（保守防误封）。 */
    public static double maxCritMultiplier(CombatStatProfile profile) {
        int cd = profile == null ? 0 : Math.max(0, profile.critDam);
        return 1.5 + cd / 100.0;
    }

    public static long applyFinalDamageOnly(long damage, CombatStatProfile profile) {
        if (damage <= 0 || profile == null) {
            return damage;
        }
        return Math.max(1L, Math.round(damage * profile.finalDamageMultiplier));
    }

    public static String profileSummary(CombatStatProfile p) {
        if (p == null || p.isEmpty()) {
            return "profile=empty";
        }
        return "damR=" + p.damR + ",bdR=" + p.bossDamR + ",nbdR=" + p.normalDamR
                + ",padR=" + p.padR + ",madR=" + p.madR
                + ",fdMul=" + String.format("%.3f", p.finalDamageMultiplier)
                + ",ignPDR=" + p.ignorePDR + ",ignMDR=" + p.ignoreMDR
                + ",cr=" + p.critRate + ",cd=" + p.critDam;
    }
}
