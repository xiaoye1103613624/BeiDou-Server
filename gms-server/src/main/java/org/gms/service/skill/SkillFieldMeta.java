package org.gms.service.skill;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 技改可编辑字段元数据：字段名 → 中文标签。
 * 顺序即 UI 列顺序；与 StatEffect.applySchemeFields 的 switch 一一对应。
 * 新字段只需在此登记 + 在 applySchemeFields 增加 case，UI 由 meta 驱动自动出列。
 */
public final class SkillFieldMeta {
    private SkillFieldMeta() {}

    /** 有序字段表（LinkedHashMap 保序）。 */
    public static final Map<String, String> FIELDS = build();

    private static Map<String, String> build() {
        Map<String, String> m = new LinkedHashMap<>();
        m.put("damage", "伤害%");
        m.put("attackCount", "攻击次数");
        m.put("mobCount", "攻击人数");
        m.put("mpCon", "MP消耗");
        m.put("hpCon", "HP消耗");
        m.put("time", "持续(ms)");
        m.put("cooltime", "冷却(秒)");
        m.put("x", "X");
        m.put("y", "Y");
        m.put("matk", "魔力");
        m.put("watk", "攻击力");
        m.put("fixdamage", "固定伤害");
        m.put("bulletCount", "子弹数");
        m.put("bulletConsume", "子弹消耗");
        return java.util.Collections.unmodifiableMap(m);
    }

    public static List<Map<String, Object>> listForUi() {
        return FIELDS.entrySet().stream()
                .map(e -> {
                    Map<String, Object> item = new LinkedHashMap<>();
                    item.put("key", e.getKey());
                    item.put("label", e.getValue());
                    return item;
                })
                .toList();
    }
}
