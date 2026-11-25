package org.gms.combat.provider;

import org.gms.client.Character;
import org.gms.client.inventory.Equip;
import org.gms.client.inventory.Item;
import org.gms.client.inventory.InventoryType;
import org.gms.combat.stat.CombatStatModifier;
import org.gms.combat.stat.CombatStatSource;
import org.gms.combat.stat.CombatStatType;

import java.util.ArrayList;
import java.util.List;

/**
 * 装备强化战斗属性来源（星之力 incPADr / incMADr）。
 *
 * <p>原生证据（仅此一部分）：
 * <ul>
 *   <li>starForce 是星数 0..25（Equip.java:81-82,85-86 / EquipSnapshot.java:940 /
 *       V1.11.15 迁移脚本:42），0=无星；</li>
 *   <li>PAD_R/MAD_R 语义为「潜能/星岩 incPADr/incMADr，客户端伤害未含，服务端校验时乘回」
 *       （CombatStatType.java:27-30）——与星之力同源；</li>
 *   <li>消费端 attackPercentMultiplier（CombatStatProfile.java:70-77）只放宽伤害上限，
 *       不改客户端面板实际伤害（AbstractDealDamageHandler.java:1048,1082-1085）。</li>
 * </ul>
 *
 * <p>诚实边界 / 重建值（非原生，可单点改）：仓库内没有 xy_equip_enhance_rule 规则表
 * （类头原注释已声明「尚未移植」），也没有 starForce 每星 → 具体属性的原生数值数据。
 * 这里给出保守的每星 incPADr/incMADr 初值（STAR_PAD_PER / STAR_MAD_PER），
 * 由开关 ENABLE 控制，默认启用；上线后应以真机伤害日志反向校准，不可当作 CMS192 官方值。
 * spark / soul 词条 id 的数值表同样缺失（EnhanceConfig7.java:177、EnhanceHandler.java:546
 * 明确预留），本 Provider 不产出它们的属性，避免臆造。
 */
public final class EnhanceStatProvider implements CombatStatProvider {

    /** 总开关：无原生规则表，关闭后本 Provider 产出空列表（安全短路）。 */
    private static final boolean ENABLE = true;

    /** 每星 incPADr%（重建值，非官方数值表）。星数上限 25（Equip.java:81）。 */
    private static final int STAR_PAD_PER = 1;

    /** 每星 incMADr%（重建值，非官方数值表）。 */
    private static final int STAR_MAD_PER = 1;

    @Override
    public List<CombatStatModifier> provide(Character chr) {
        List<CombatStatModifier> out = new ArrayList<>();
        if (!ENABLE || chr == null) {
            return out;
        }
        for (Item item : chr.getInventory(InventoryType.EQUIPPED)) {
            if (!(item instanceof Equip eq)) {
                continue;
            }
            int stars = eq.getStarForce();
            if (stars <= 0) {
                continue;
            }
            // 星数上限 25（Equip.java:81），夹取防止脏值放大上限。
            int sf = Math.min(stars, 25);
            int pad = STAR_PAD_PER * sf;
            int mad = STAR_MAD_PER * sf;
            // sourceId 带槽位，避免不同装备同来源混淆（CombatStatResolver 不去重）。
            String srcBase = "enhance:star:slot" + item.getPosition();
            if (pad > 0) {
                out.add(new CombatStatModifier(CombatStatType.PAD_R, pad,
                        CombatStatSource.ENHANCE, srcBase + ":pad"));
            }
            if (mad > 0) {
                out.add(new CombatStatModifier(CombatStatType.MAD_R, mad,
                        CombatStatSource.ENHANCE, srcBase + ":mad"));
            }
        }
        return out;
    }
}
