package org.gms.combat.stat;

/**
 * 单条战斗属性修饰条目。sourceId 形如 "set:total" / "enhance:star:15" / "item:1702473"，便于伤害日志回放追溯。
 */
public record CombatStatModifier(
        CombatStatType type,
        int value,
        CombatStatSource source,
        String sourceId,
        int priority
) {
    public CombatStatModifier(CombatStatType type, int value, CombatStatSource source, String sourceId) {
        this(type, value, source, sourceId, 0);
    }
}
