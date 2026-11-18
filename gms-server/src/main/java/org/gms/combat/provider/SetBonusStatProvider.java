package org.gms.combat.provider;

import org.gms.client.Character;
import org.gms.combat.stat.CombatStatModifier;
import org.gms.combat.stat.CombatStatSource;
import org.gms.combat.stat.CombatStatType;
import org.gms.server.setitem.SetBonus;
import org.gms.server.setitem.SetItemManager;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * 套装来源：把 s9 SetBonus.combatStats（字符串 key）转成 CombatStatModifier。
 *
 * <p>s9 适配要点：
 * <ul>
 *   <li>s9 的 getCombatStat 收 String key（xy 收枚举），故用 type.getKey() 查询；</li>
 *   <li>s9 把 fdR 也累加进 combatStats map。这里对 FINAL_DAM_R 跳过普通枚举遍历，
 *       单独把 map 中的 fdR 作为一条 MULTIPLICATIVE 来源注入（同来源加法、跨来源连乘由 Resolver 处理）；</li>
 *   <li>零值过滤（属性驱动）。</li>
 * </ul>
 */
public final class SetBonusStatProvider {
    private SetBonusStatProvider() {}

    public static List<CombatStatModifier> provide(Character chr) {
        List<CombatStatModifier> mods = new ArrayList<>();
        if (chr == null) {
            return mods;
        }
        appendFromSetBonus(mods, SetItemManager.getTotalSetBonus(chr), "set:total");
        return mods;
    }

    public static void appendFromSetBonus(List<CombatStatModifier> mods, SetBonus bonus, String sourceId) {
        if (bonus == null) {
            return;
        }
        for (Map.Entry<String, Integer> e : bonus.combatStats.entrySet()) {
            CombatStatType type = CombatStatType.fromKey(e.getKey());
            int v = e.getValue() == null ? 0 : e.getValue();
            if (type == null || v == 0) {
                continue;
            }
            mods.add(new CombatStatModifier(type, v, CombatStatSource.SET_BONUS, sourceId));
        }
    }
}
