package org.gms.combat.provider;

import org.gms.client.Character;
import org.gms.combat.stat.CombatStatModifier;

import java.util.List;

/** 战斗属性来源契约：只产出 Modifier，不直接改伤害公式。新增来源 = 新增实现，零改公式层。 */
public interface CombatStatProvider {
    List<CombatStatModifier> provide(Character chr);
}
