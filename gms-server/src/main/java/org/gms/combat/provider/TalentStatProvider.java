package org.gms.combat.provider;

import org.gms.client.Character;
import org.gms.combat.stat.CombatStatModifier;

import java.util.ArrayList;
import java.util.List;

/**
 * 天赋战斗属性来源占位。与目标/攻击类型相关的效果按次命中在别处结算，不进面板 Profile。
 */
public final class TalentStatProvider implements CombatStatProvider {
    @Override
    public List<CombatStatModifier> provide(Character chr) {
        return new ArrayList<>();
    }
}
