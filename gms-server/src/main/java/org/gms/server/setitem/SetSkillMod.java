package org.gms.server.setitem;

/** 套装技能扩展（段数/等级），从 xy 分支照搬（无 combat.stat 依赖）。 */
public record SetSkillMod(int skillId, int addAttackCount, int addLevel, String type) {
    public static SetSkillMod attackCount(int skillId, int add) {
        return new SetSkillMod(skillId, add, 0, "attackCount");
    }

    public static SetSkillMod level(int skillId, int add) {
        return new SetSkillMod(skillId, 0, add, "level");
    }
}
