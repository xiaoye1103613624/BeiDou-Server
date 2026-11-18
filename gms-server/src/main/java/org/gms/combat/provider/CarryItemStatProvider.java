package org.gms.combat.provider;

import org.gms.client.Character;
import org.gms.combat.stat.CombatStatJson;
import org.gms.combat.stat.CombatStatModifier;
import org.gms.combat.stat.CombatStatSource;

import java.util.ArrayList;
import java.util.List;

/**
 * 携带物（背包内生效道具）战斗属性来源（规则表 xy_carry_item_stat 尚未移植，当前为占位）。
 * 规则表就位后用 {@link CombatStatJson#fromCarryStatsJson} 产出 Modifier。
 */
public final class CarryItemStatProvider implements CombatStatProvider {
    @Override
    public List<CombatStatModifier> provide(Character chr) {
        return new ArrayList<>();
    }
}
