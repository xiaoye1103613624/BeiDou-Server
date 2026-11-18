package org.gms.combat.provider;

import org.gms.client.Character;
import org.gms.combat.stat.CombatStatModifier;

import java.util.ArrayList;
import java.util.List;

/** 装备潜能战斗属性来源（PotentialHyperService 尚未移植，当前为占位）。 */
public final class PotentialStatProvider implements CombatStatProvider {
    @Override
    public List<CombatStatModifier> provide(Character chr) {
        return new ArrayList<>();
    }
}
