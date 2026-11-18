package org.gms.combat.provider;

import org.gms.client.Character;

/**
 * 套装 skillMods（如 addAttackCount）查询入口。
 *
 * <p>s9 的 SetItemManager 尚未解析 skillMods（P3 周边），当前返回 0 占位；
 * 待段数加成移植后改为读取套装缓存。
 */
public final class SkillModProvider {
    private SkillModProvider() {}

    public static int addAttackCount(Character chr, int skillId) {
        return 0;
    }
}
