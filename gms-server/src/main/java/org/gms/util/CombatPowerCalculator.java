package org.gms.util;

import org.gms.client.Character;
import org.gms.client.inventory.InventoryType;
import org.gms.client.inventory.Item;
import org.gms.client.inventory.WeaponType;
import org.gms.combat.stat.CombatStatProfile;
import org.gms.server.ItemInformationProvider;

/**
 * 官方战力（Combat Power）计算 —— spawn 包下发用。
 *
 * <p>公式输入（Nexon 官方游戏情报「전투력과 특수 스탯」确认）：
 * 主属性 + 副属性 + 攻击力/魔力 + 伤害% + Boss伤害% + 最终伤害% + 暴击伤害%，
 * 按武器类型系数修正。排除等级 / 无视防御 / 神秘 / 武器常数等职业差异项。
 *
 * <p>底层口径全部复用项目现有权威实现，禁止编造系数：
 * <ul>
 *   <li>武器系数 = {@link WeaponType#getMaxDamageMultiplier()}（WeaponType.java:24-44，
 *       BOW=3.4 / CLAW=3.6 / GUN=3.6 / SWORD1H=4.0 / SWORD2H=4.6 / STAFF=3.6 / WAND=3.6 / …），
 *       职业→武器类型映射 = {@link ItemInformationProvider#getWeaponType(int)}
 *       （ItemInformationProvider.java:734-741）。</li>
 *   <li>基础伤害（主/副属性 × 武器系数 × 攻击力）= {@link Character#calculateMaxBaseDamage(int, WeaponType)}
 *       （Character.java:925-942）与 {@link Character#calculateMaxBaseMagicDamage(int)}
 *       （Character.java:965-980），物理/法术取较大者作为职业自适应近似。</li>
 *   <li>百分比乘区 = {@link CombatStatProfile}（Character.java:286-301 缓存，
 *       CombatProfileService.java:62-68 多来源聚合）：damR/bossDamR 加算（CombatStatProfile.java:18-20）、
 *       finalDamageMultiplier 独立连乘（CombatStatProfile.java:26/164-176）、critDam 加算
 *       （CombatStatProfile.java:25）。</li>
 * </ul>
 *
 * <p>罕见职业处理：恶魔复仇者（Job.DEMON_SLAYER，HP 主属性）与尖兵（Job.XENON，三主属性）
 * 的官方战力有职业专属修正系数（见 maplestorywiki.net/w/Combat_Power）。s9 的属性聚合
 * （localstr/localdex/localluk）未实现 HP 主属性与三主属性专属换算，故此处按项目现有属性
 * 取通用口径，结果对这两个职业为近似值 —— 已在报告中如实标注，未编造修正系数。
 *
 * <p>本方法在 spawn 热路径调用，任何异常都吞掉返回 0，绝不让属性异常导致 spawn 包构造失败。
 */
public final class CombatPowerCalculator {

    private CombatPowerCalculator() {
    }

    /**
     * 计算角色官方战力。
     *
     * @param chr 目标角色
     * @return 战力整数（clamp 到 int 范围），角色为 null 或属性异常时返回 0
     */
    public static int calculateCombatPower(Character chr) {
        if (chr == null) {
            return 0;
        }
        try {
            // 1. 武器类型：从已装备武器取，未装备按 NOT_A_WEAPON（系数 0）
            WeaponType weaponType = WeaponType.NOT_A_WEAPON;
            Item weapon = chr.getInventory(InventoryType.EQUIPPED).getItem((short) -11);
            if (weapon != null) {
                weaponType = ItemInformationProvider.getInstance().getWeaponType(weapon.getItemId());
            }

            // 2. 基础伤害：复用项目权威公式（含武器系数 + 主/副属性映射 + 攻击力）
            //    物理/法术取较大者：物理职业魔攻极低、法系职业物攻极低，max 即职业自适应。
            int watk = Math.max(0, chr.getTotalWatk());
            int matk = Math.max(0, chr.getTotalMagic());
            int physicalBase = chr.calculateMaxBaseDamage(watk, weaponType);
            int magicBase = Math.max(0, chr.calculateMaxBaseMagicDamage(matk));
            double base = Math.max(physicalBase, magicBase);

            // 3. 百分比乘区（CombatStatProfile 多来源聚合，见类注释）
            CombatStatProfile profile = chr.getCombatStatProfile();
            if (profile == null) {
                profile = CombatStatProfile.EMPTY;
            }
            // 伤害% + Boss伤害% 同属加算池（CombatStatProfile.java:135-153）
            double damageMultiplier = 1.0 + (profile.damR + profile.bossDamR) / 100.0;
            // 最终伤害% 各来源独立连乘（CombatStatProfile.java:164-176）
            double finalMultiplier = profile.finalDamageMultiplier > 0 ? profile.finalDamageMultiplier : 1.0;
            // 暴击伤害% 为额外增量项，基础暴击 35% 属职业常数、按需求排除
            double critMultiplier = 1.0 + Math.max(0, profile.critDam) / 100.0;

            double combatPower = base * damageMultiplier * finalMultiplier * critMultiplier;
            if (combatPower <= 0) {
                return 0;
            }
            if (combatPower >= Integer.MAX_VALUE) {
                return Integer.MAX_VALUE;
            }
            return (int) Math.floor(combatPower);
        } catch (Throwable t) {
            // spawn 热路径：属性聚合异常不能中断 spawn 包，退化为 0
            return 0;
        }
    }
}
