package org.gms.server.weather;

import org.gms.server.life.Element;
import org.gms.server.life.ElementalEffectiveness;
import org.gms.server.life.Monster;

/**
 * 天气×元素伤害缩放（2026-11-23），供伤害 handler 在热路径调用。
 *
 * <p>玩家→怪：按 {@code skill.element}（WZ elemAttr 权威）取天气倍率；
 * 怪→玩家：按怪物自身元素（从抗性表 IMMUNE/STRONG 推导，用户拍板 1A）取倍率。
 * 室外门禁由 Manager 内部 skyForMap + isNight 承担，室内地图天气为 CLEAR 时
 * 命中的是"晴天"规则——为避免室内误加成，调用方须传 hasVisibleSky 判定结果。
 */
public final class WeatherElementDamage {
    private WeatherElementDamage() { }

    /** scope 与 migration 一致：0=玩家技能 / 1=怪物承受 / 2=怪物攻击。 */
    public static final int SCOPE_SKILL = 0;
    public static final int SCOPE_MONSTER_IN = 1;
    public static final int SCOPE_MONSTER_OUT = 2;

    /** 玩家技能伤害倍率：只对带元素技能生效（NEUTRAL 不缩放），否则 1.0。 */
    public static double scaleFactor(Element skillElement, int mapId, boolean visibleSky, int scope) {
        if (skillElement == null || skillElement == Element.NEUTRAL || !visibleSky) return 1.0;
        return WeatherElementManager.multiplierForMap(mapId, skillElement, scope);
    }

    /** 按倍率缩放单条伤害明细（保底 ≥1、保留负数暴击标志、夹到 int 上限）。 */
    public static long scaleValue(long damage, double m) {
        if (damage == 0 || m == 1.0) return damage;
        return scaleSigned(damage, m);
    }

    /**
     * 玩家技能伤害倍率：只对带元素技能生效（NEUTRAL 不缩放）。
     * 负值（暴击标志）保持符号语义，绝对值缩放到至少 1，Integer 范围内夹断。
     */
    public static long scaleSkillDamage(Element skillElement, long damage, int mapId, boolean visibleSky) {
        return scaleValue(damage, scaleFactor(skillElement, mapId, visibleSky, SCOPE_SKILL));
    }

    /** 怪物承受倍率（用于怪物自身属性被天气增强/削弱）：返回值 <1 表示受伤减少。 */
    public static double monsterInMultiplier(Monster monster, int mapId, boolean visibleSky) {
        if (!visibleSky) return 1.0;
        Element own = ownElement(monster);
        if (own == null) return 1.0;
        return WeatherElementManager.multiplierForMap(mapId, own, SCOPE_MONSTER_IN);
    }

    /** 怪物攻击倍率：怪物自身元素被天气眷顾 → 攻击增强。 */
    public static double monsterOutMultiplier(Monster monster, int mapId, boolean visibleSky) {
        if (!visibleSky) return 1.0;
        Element own = ownElement(monster);
        if (own == null) return 1.0;
        return WeatherElementManager.multiplierForMap(mapId, own, SCOPE_MONSTER_OUT);
    }

    /**
     * 怪物"自身元素"= 抗性表里 IMMUNE/STRONG 的第一项（用户选 1A：从已同步的抗性推导）。
     * 无显式自身元素字段——这是推导语义；若 WZ 同时给多个 IMMUNE/STRONG，取枚举序最小者，
     * 行为确定。WEAK 视为"相克属性"，不作为自身元素。
     */
    public static Element ownElement(Monster monster) {
        if (monster == null) return null;
        Element best = null;
        for (Element e : Element.values()) {
            if (e == Element.NEUTRAL || e == Element.PHYSICAL) continue;
            ElementalEffectiveness eff = monster.getElementalEffectiveness(e);
            if (eff == ElementalEffectiveness.IMMUNE || eff == ElementalEffectiveness.STRONG) {
                if (best == null || e.getValue() < best.getValue()) best = e;
            }
        }
        return best;
    }

    /** 缩放并保底：正数结果至少 1（0 被当 MISS），保留负数暴击标志，夹到 int 上限。 */
    private static long scaleSigned(long damage, double m) {
        boolean negative = damage < 0;
        long abs = Math.abs(damage);
        long scaled = Math.round(abs * m);
        if (scaled < 1L) scaled = 1L;
        if (scaled > Integer.MAX_VALUE) scaled = Integer.MAX_VALUE;
        return negative ? -scaled : scaled;
    }
}
