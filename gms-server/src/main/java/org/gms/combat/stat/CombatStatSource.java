package org.gms.combat.stat;

/** 战斗属性来源，用于来源追溯（sourceId）与同来源去重。 */
public enum CombatStatSource {
    SET_BONUS,
    EQUIP,
    ENHANCE,
    CARRY_ITEM,
    SKILL_BUFF,
    SKILL_PASSIVE,
    EVENT,
    TALENT,
    GM
}
