package org.gms.combat;

import org.gms.combat.damage.DamageCalculator;
import org.gms.combat.damage.DefenseCalculator;
import org.gms.combat.stat.*;
import org.gms.server.life.MonsterStats;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * 官方伤害公式三条数值示例（《伤害设计的简单逻辑.md》§1.3 / Wiki Damage_Formula）护栏。
 * 用 CombatStatCaps.defaults() 避免依赖 Spring 上下文。
 */
class CombatStatResolverTest {
    private final CombatStatResolver resolver = new CombatStatResolver(CombatStatCaps.defaults());

    private static CombatStatModifier mod(CombatStatType t, int v) {
        return new CombatStatModifier(t, v, CombatStatSource.SET_BONUS, "test");
    }

    @Test
    void emptyModifiersShortCircuit() {
        CombatStatProfile p = resolver.resolve(List.of());
        assertSame(CombatStatProfile.EMPTY, p);
        assertTrue(p.isEmpty());
        // 属性驱动：无来源时乘区全部为 1
        assertEquals(1.0, p.damagePercentMultiplier(null));
        assertEquals(1.0, p.finalDamageMultiplier);
        assertEquals(1.0, p.attackPercentMultiplier(false));
    }

    @Test
    void zeroValuesAreIgnored() {
        CombatStatProfile p = resolver.resolve(List.of(
                mod(CombatStatType.DAM_R, 0),
                mod(CombatStatType.FINAL_DAM_R, 0)));
        assertTrue(p.isEmpty());
    }

    @Test
    void additivePoolAppliesOnceWithDilution() {
        // 示例：damR 50 + bossDamR 10 打 Boss => 加法池 60%，一次乘算 1.6
        CombatStatProfile p = resolver.resolve(List.of(
                mod(CombatStatType.DAM_R, 50),
                mod(CombatStatType.BOSS_DAM_R, 10)));
        MonsterStats boss = new MonsterStats();
        boss.setBoss(true);
        assertEquals(60, p.effectiveDamR(boss));
        assertEquals(1.6, p.damagePercentMultiplier(boss), 1e-9);
        // 对比"独立相乘"1.5*1.1=1.65，证明是加法池（有稀释）
        assertTrue(p.damagePercentMultiplier(boss) < 1.65);
    }

    @Test
    void finalDamageSourcesMultiplyIndependently() {
        // 示例：20% + 15% 两来源 => 1.2 * 1.15 = 1.38（无稀释）
        CombatStatProfile p = resolver.resolve(List.of(
                mod(CombatStatType.FINAL_DAM_R, 20),
                mod(CombatStatType.FINAL_DAM_R, 15)));
        assertEquals(2, p.finalDamageSources.size());
        assertEquals(1.38, p.finalDamageMultiplier, 1e-9);
    }

    @Test
    void ignoreDefenseMultipliesSources() {
        // 官方：各来源豁免连乘 100×(1-(1-0.9)(1-0.6)) = 96，非加法 150 cap 100。
        CombatStatProfile p = resolver.resolve(List.of(
                mod(CombatStatType.IGNORE_PDR, 90),
                mod(CombatStatType.IGNORE_PDR, 60)));
        assertEquals(96, p.ignorePDR);
        // 单来源不变
        assertEquals(30, resolver.resolve(List.of(mod(CombatStatType.IGNORE_PDR, 30))).ignorePDR);
        // 极端多来源逼近 100 但不超 cap
        CombatStatProfile many = resolver.resolve(List.of(
                mod(CombatStatType.IGNORE_PDR, 50),
                mod(CombatStatType.IGNORE_PDR, 50),
                mod(CombatStatType.IGNORE_PDR, 50)));
        assertEquals(88, many.ignorePDR); // 1-0.5^3 = 0.875 → 88
    }

    @Test
    void fixedDefenseConversionFallback() {
        // v83 无 PDRate 时固定防御换算：pd/(pd+K)*100，封顶 90
        assertEquals(50, DefenseCalculator.convertFixedDefenseToRate(1000, 1000));
        assertEquals(90, DefenseCalculator.convertFixedDefenseToRate(100000, 1000));
        assertEquals(0, DefenseCalculator.convertFixedDefenseToRate(0, 1000));
    }

    @Test
    void critMultiplierUsesOfficialRange() {
        // 官方暴击区间 [1.2+cd, 1.5+cd]，重算取中点 1.35+cd，反作弊上限取上界 1.5+cd。
        CombatStatProfile p = resolver.resolve(List.of(mod(CombatStatType.CRIT_DAM, 30)));
        assertEquals(1.65, DamageCalculator.critMultiplier(p), 1e-9);   // 1.35+0.30 中点
        assertEquals(1.80, DamageCalculator.maxCritMultiplier(p), 1e-9); // 1.50+0.30 上界
    }

    @Test
    void profileOnlyAddsUncomputedMultipliers() {
        // 校验路径：客户端上报 10000，damR 50 + fd 20% => 10000*1.5*1.2=18000
        CombatStatProfile p = resolver.resolve(List.of(
                mod(CombatStatType.DAM_R, 50),
                mod(CombatStatType.FINAL_DAM_R, 20)));
        long result = DamageCalculator.applyCombatProfile(10000L, p, null, false);
        assertEquals(18000L, result);
    }
}
