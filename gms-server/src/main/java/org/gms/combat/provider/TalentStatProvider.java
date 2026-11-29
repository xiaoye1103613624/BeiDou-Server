package org.gms.combat.provider;

import org.gms.client.Character;
import org.gms.combat.stat.CombatStatModifier;
import org.gms.combat.stat.CombatStatSource;
import org.gms.combat.stat.CombatStatType;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * 天赋战斗属性来源（2026-11-29 天赋系统）。
 *
 * <p>读取角色已学天赋等级（Character.talentLevels），按 TalentConfig 映射成
 * CombatStatModifier（source=TALENT），经 CombatStatResolver 聚合进 CombatStatProfile，
 * 由 0x175 下发即可真实生效——面板与伤害乘区都吃到，零改包结构。
 *
 * <p>与目标/攻击类型相关的效果（逐病种抗性、元素抗性、HP上限、经验倍率等）
 * 按次命中在别处结算，不进面板 Profile（见 PLAN.md 阶段2）。
 */
public final class TalentStatProvider implements CombatStatProvider {
    @Override
    public List<CombatStatModifier> provide(Character chr) {
        List<CombatStatModifier> out = new ArrayList<>();
        if (chr == null) {
            return out;
        }
        for (Map.Entry<Integer, Integer> e : chr.getTalentLevels().entrySet()) {
            int talentId = e.getKey();
            int level = e.getValue();
            if (level <= 0) {
                continue;
            }
            TalentConfig.Entry cfg = TalentConfig.get(talentId);
            if (cfg == null) {
                continue;  // 非面板类天赋由独立通道处理
            }
            int value = cfg.perLevel() * level;
            out.add(new CombatStatModifier(
                    cfg.type(), value, CombatStatSource.TALENT,
                    "talent:" + talentId + ":lv" + level));
        }
        return out;
    }
}
