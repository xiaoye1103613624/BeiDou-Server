package org.gms.combat.format;

import org.gms.combat.stat.CombatStatType;
import org.gms.server.setitem.SetBonus;

import java.util.Map;

/**
 * 战斗属性文案格式化（供 Web preview / tooltips 复用）。
 *
 * <p>s9 适配：s9 无 SetBonusColor 枚举，故用 MS 颜色码字面量（默认 #g 绿）。
 * 现有 SetItemManager.buildSetBonusText 链路已正常工作，本类不替换它，仅作扩展点。
 */
public final class CombatStatFormatter {
    private CombatStatFormatter() {}

    public static void appendCombatStatLines(StringBuilder sb, SetBonus bonus) {
        appendCombatStatLines(sb, bonus, "#g");
    }

    public static void appendCombatStatLines(StringBuilder sb, SetBonus bonus, String prefix) {
        if (bonus == null || bonus.combatStats.isEmpty()) {
            return;
        }
        String p = prefix != null ? prefix : "#g";
        for (CombatStatType type : CombatStatType.values()) {
            Integer v = bonus.combatStats.get(type.getKey());
            if (v != null && v != 0) {
                String suffix = isPercentType(type) ? "%" : "";
                sb.append(p).append(type.getLabel()).append(" +").append(v).append(suffix).append("#k\r\n");
            }
        }
    }

    public static void appendCombatStatLines(StringBuilder sb, Map<String, Integer> combatStats, String prefix) {
        if (combatStats == null || combatStats.isEmpty()) {
            return;
        }
        String p = prefix != null ? prefix : "#g";
        for (Map.Entry<String, Integer> e : combatStats.entrySet()) {
            CombatStatType type = CombatStatType.fromKey(e.getKey());
            if (type == null || e.getValue() == null || e.getValue() == 0) {
                continue;
            }
            sb.append(p).append(type.getLabel()).append(" +").append(e.getValue())
                    .append(isPercentType(type) ? "%" : "").append("#k\r\n");
        }
    }

    private static boolean isPercentType(CombatStatType type) {
        return true; // 当前全部战斗属性均为百分比语义
    }
}
