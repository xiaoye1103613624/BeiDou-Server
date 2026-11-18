package org.gms.combat.provider;

import org.gms.client.Character;
import org.gms.combat.stat.CombatStatModifier;

import java.util.ArrayList;
import java.util.List;

/**
 * 技能 / 药水 Buff → CombatStat 占位。
 *
 * <p>v83 的 WATK/MATK/SharpEyes/技能倍率已在客户端伤害公式内，再映射会双重计算，故不接入。
 * 只有"客户端不含"的扩展 Buff（如高版本 indieDamR）才在此追加。
 */
public final class BuffStatProvider implements CombatStatProvider {
    @Override
    public List<CombatStatModifier> provide(Character chr) {
        return new ArrayList<>();
    }
}
