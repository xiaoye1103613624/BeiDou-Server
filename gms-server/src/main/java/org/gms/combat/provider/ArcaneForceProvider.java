/*
 * 神秘之力（Arcane Force）战斗属性来源占位 —— 197 TMS280 → s9 移植（2026-11-25）。
 *
 * <p><b>关键语义：该属性用于地图门槛校验，不进伤害乘区。</b>
 * 197 的 Arcane Force 是「地图进入门槛值」（例如某地图要求 150 神秘之力），
 * 不是伤害%、Boss%、无视防御这类乘区。CombatStatType 里没有"神秘之力"专用键，
 * 因此本 Provider <b>不产任何 Modifier</b>，避免把门槛值错误叠加进伤害公式。
 *
 * <p>本类刻意<b>不注册</b>到 CombatProfileService.EXTRA_PROVIDERS（不改 CombatProfileService，
 * 避免空 Provider 干扰既有伤害聚合）；留作独立工具类，供地图进入校验处显式调用
 * {@link #getArcaneForce(int)} 取门槛值。
 *
 * <p>诚实边界：地图门槛校验调用点尚未接入（197 地图配置/WZ 门槛表未移植）；
 * 数值源为 ArcaneForceService 的进程内缓存（非 DB、未挂 Character，重启丢失）。
 * Force Atom 技能特效（197 MapleForce.java 的 oid/矩形/坐标）属技能动画范畴，本次明确排除。
 */
package org.gms.combat.provider;

import org.gms.client.Character;
import org.gms.combat.stat.CombatStatModifier;
import org.gms.service.ArcaneForceService;

import java.util.List;

/** 神秘之力独立工具类：不进伤害乘区；仅提供地图门槛校验用的数值。 */
public final class ArcaneForceProvider implements CombatStatProvider {
    @Override
    public List<CombatStatModifier> provide(Character chr) {
        // 强制不产 Modifier：神秘之力是地图门槛值，不是伤害乘区（见类注释）。
        return List.of();
    }

    /** 地图门槛校验入口：取角色神秘之力（来自 ArcaneForceService 缓存，已与 DB 双向同步）。 */
    public int getArcaneForce(int cid) {
        return ArcaneForceService.getArcaneForce(cid);
    }

    /** 地图门槛校验入口：取角色奥术之力（来自 ArcaneForceService 缓存，已与 DB 双向同步）。 */
    public int getAuthenticForce(int cid) {
        return ArcaneForceService.getAuthenticForce(cid);
    }

    /**
     * 地图进入门槛校验（2026-12-02 PLAN-ARCANE）：显式调用，供 ChangeMapHandler 等进入流程接入。
     * 神秘之力是「地图进入门槛值」，不进伤害乘区（见类注释），故以独立布尔返回，不改 provide()。
     *
     * @param cid         角色 id
     * @param requiredForce 地图要求的神秘之力门槛（0=无门槛，恒通过）
     * @return true=满足门槛或无门槛
     */
    public boolean canEnterMap(int cid, int requiredForce) {
        if (requiredForce <= 0) {
            return true;
        }
        return ArcaneForceService.getArcaneForce(cid) >= requiredForce;
    }

    /**
     * 神秘徽章槽位门槛校验：地图/玩法要求「已解锁第 N 槽」时调用（本端扩展，wire 70..75）。
     *
     * @param cid  角色 id
     * @param slot 槽位 1..6
     * @return true=已解锁
     */
    public boolean isMysticSlotUnlocked(int cid, int slot) {
        return ArcaneForceService.isSlotUnlocked(cid, slot);
    }
}
