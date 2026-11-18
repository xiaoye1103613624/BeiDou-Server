package org.gms.combat.provider;

import org.gms.client.Character;
import org.gms.combat.stat.CombatStatJson;
import org.gms.combat.stat.CombatStatModifier;
import org.gms.combat.stat.CombatStatSource;

import java.util.ArrayList;
import java.util.List;

/**
 * 装备强化战斗属性来源（规则表 xy_equip_enhance_rule 尚未移植，当前为占位）。
 *
 * <p>规则表就位后，此处按装备 starLevel 调
 * {@link CombatStatJson#fromEnhanceStatsJson(String, int, CombatStatSource, String)} 产出 Modifier。
 */
public final class EnhanceStatProvider implements CombatStatProvider {
    @Override
    public List<CombatStatModifier> provide(Character chr) {
        return new ArrayList<>();
    }
}
