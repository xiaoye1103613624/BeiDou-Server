package org.gms.combat.provider;

import org.gms.client.Character;
import org.gms.client.inventory.Equip;
import org.gms.client.inventory.Item;
import org.gms.client.inventory.InventoryType;
import org.gms.combat.stat.CombatStatModifier;
import org.gms.combat.stat.CombatStatSource;
import org.gms.combat.stat.CombatStatType;
import org.gms.server.ItemOptionData;
import org.gms.server.ItemOptionData.OptionLevel;
import org.gms.server.ItemOptionData.OptionType;

import java.util.ArrayList;
import java.util.List;

/**
 * 装备潜能战斗属性来源：按 Equip 槽位里存的 197 六位 option id 查 ItemOption.img 真实数据。
 *
 * <p>数据链路（「整体切到 197 的 6 位 option id，三端同步」拍板的服务端部分）：
 * <pre>
 *   Equip.potential1..3 / bonusPotential1..2（槽位存 option id，0=空）
 *     -> ItemOptionData.getOption(id) 查 197 TMS280 ItemOption.img.xml（6 位 id + 20~25 级）
 *       -> 每级 EnumMap&lt;OptionType, Integer&gt; 真实数值
 *         -> 本类映射成 CombatStatType 发给 CombatStatResolver
 * </pre>
 *
 * <p>已映射的 6 个键（197 属性名 -> s9 CombatStatType，数据值来自 XML，不再用重建值）：
 * <ul>
 *   <li>incPADr -> PAD_R（攻击力%）</li>
 *   <li>incMADr -> MAD_R（魔法力%）</li>
 *   <li>incDAMr -> DAM_R（伤害%）；若同级含 boss=1 标记则改映射 BOSS_DAM_R（首领伤害%），
 *       依据 197 文案「攻击首领怪物时的伤害+#incDAMr%」及数据实测：19 个 option 带 boss=1，
 *       17 个不带，两者语义不同不可混算；</li>
 *   <li>incCr -> CRIT_RATE（暴击率%）</li>
 *   <li>ignoreTargetDEF -> IGNORE_PDR（无视防御率%，MULTIPLICATIVE_IGNORE 叠加）</li>
 * </ul>
 *
 * <p>等级选择：取该 option 的满级（{@code levels.size()}），而非 Equip.itemLevel。
 * 理由：s9 Equip 只有 itemLevel（装备升级等级 1..n，与潜能等级无关），197 原生潜能等级存在
 * 独立的 optionLevel 字段里，s9 未同步该字段（改它要动协议/DB，超出本次范围）。在缺少等级
 * 来源前取满级作为可读的保守值，并在此显式标注——若后续同步了 optionLevel 字段，改一处
 * resolveLevel() 即可。不改 Equip、协议或 DB。
 *
 * <p>诚实边界：option id 无数据 / id=0 / 属性未映射到 CombatStatType 时不产出 Modifier，
 * 不回退旧的 GRADE_PAD_R/GRADE_MAD_R 猜测值（旧版重建值已删除）。
 * sourceId 带槽位名 + slot + id，保证不同装备/不同行不被当成同来源覆盖（Resolver 不去重）。
 */
public final class PotentialStatProvider implements CombatStatProvider {

    /** 潜能槽定义：槽名用于 sourceId；调用方按序传入 Equip 的 5 个 id。 */
    private static final String[] SLOTS = {"p1", "p2", "p3", "bp1", "bp2"};

    @Override
    public List<CombatStatModifier> provide(Character chr) {
        List<CombatStatModifier> out = new ArrayList<>();
        if (chr == null) {
            return out;
        }
        for (Item item : chr.getInventory(InventoryType.EQUIPPED)) {
            if (!(item instanceof Equip eq)) {
                continue;
            }
            // 主潜能 3 条 + 附加潜能 2 条；每条 id 独立查真实 option 数据。
            appendLine(out, eq.getPotential1(), SLOTS[0], item, eq);
            appendLine(out, eq.getPotential2(), SLOTS[1], item, eq);
            appendLine(out, eq.getPotential3(), SLOTS[2], item, eq);
            appendLine(out, eq.getBonusPotential1(), SLOTS[3], item, eq);
            appendLine(out, eq.getBonusPotential2(), SLOTS[4], item, eq);
        }
        return out;
    }

    /**
     * 单槽处理：查表 -> 选级 -> 映射 -> 产出 Modifier。
     * 无数据（id<=0 / 表缺失 / 属性无映射）时静默返回，不臆造数值。
     */
    private static void appendLine(List<CombatStatModifier> out, int id, String line, Item item, Equip eq) {
        if (id <= 0) {
            return;
        }
        List<OptionLevel> levels = ItemOptionData.getInstance().getOption(id);
        if (levels == null || levels.isEmpty()) {
            return;
        }
        int level = resolveLevel(levels, eq);
        OptionLevel data = levels.get(level - 1);
        if (data == null) {
            return;
        }
        // sourceId 带槽位 + slot + id + level，便于伤害日志回放时定位是哪一条潜能。
        String srcBase = "potential:" + line + ":slot" + item.getPosition() + ":id" + id + ":lv" + level;

        addMapped(out, data, OptionType.incPADr, CombatStatType.PAD_R, srcBase, "padR");
        addMapped(out, data, OptionType.incMADr, CombatStatType.MAD_R, srcBase, "madR");
        addMapped(out, data, OptionType.incCr, CombatStatType.CRIT_RATE, srcBase, "cr");
        // incCriticaldamage -> CRIT_DAM（暴击伤害%）：CombatStatType.CRIT_DAM("cd") 一一对应，
        // 197 ItemOption.img 实测 200 处（如暴击伤害词条），语义明确，直接映射（2026-11-25 补）。
        addMapped(out, data, OptionType.incCriticaldamage, CombatStatType.CRIT_DAM, srcBase, "critDam");
        addMapped(out, data, OptionType.ignoreTargetDEF, CombatStatType.IGNORE_PDR, srcBase, "ignorePdr");
        // 1B 接真（2026-11-28）：0x175 尾部 4 项在 ItemOptionData.OptionType 已有 option id，
        // 但此前 PotentialStatProvider 未映射、CombatStatType 无对应键 → 一直下发 0。
        // 现补映射，使装备潜能真正驱动这些属性（数据层有 id，消费链补齐）。
        addMapped(out, data, OptionType.incAsrR, CombatStatType.ASR_R, srcBase, "asrR");
        addMapped(out, data, OptionType.ignoreDAMr, CombatStatType.DAMAGE_REDUCE, srcBase, "damageReduce");
        addMapped(out, data, OptionType.incRewardProp, CombatStatType.ITEM_DROP, srcBase, "itemDrop");
        addMapped(out, data, OptionType.incMesoProp, CombatStatType.MESO_DROP, srcBase, "mesoDrop");

        // incDAMr 依同级 boss 标记分叉：boss=1 -> BOSS_DAM_R，否则 -> DAM_R。
        Integer dam = data.get(OptionType.incDAMr);
        if (dam != null && dam != 0) {
            CombatStatType type = data.has(OptionType.boss) && data.get(OptionType.boss) == 1
                    ? CombatStatType.BOSS_DAM_R : CombatStatType.DAM_R;
            out.add(new CombatStatModifier(type, dam, CombatStatSource.EQUIP,
                    srcBase + ":" + (type == CombatStatType.BOSS_DAM_R ? "boss" : "damR")));
        }
    }

    /** 通用单键映射：值为 0 或缺键都不产出（0 在面板上无意义，避免无谓 Modifier 干扰日志）。 */
    private static void addMapped(List<CombatStatModifier> out, OptionLevel data, OptionType optionKey,
                                  CombatStatType statType, String srcBase, String suffix) {
        Integer value = data.get(optionKey);
        if (value != null && value != 0) {
            out.add(new CombatStatModifier(statType, value, CombatStatSource.EQUIP, srcBase + ":" + suffix));
        }
    }

    /**
     * 潜能等级解析：当前固定取满级（levels.size()）。
     *
     * <p>不取 eq.getItemLevel()：那是装备升级等级，与 197 潜能 optionLevel 语义无关；
     * 不取 0 或 1：低等级 option 大量为 0 值（如 000601 的 level1 incDAMr=0），无法体现潜能。
     * 后续若同步 optionLevel 字段（需改协议/DB），在此改为读取该字段并 clamp 到 levels.size()。
     */
    private static int resolveLevel(List<OptionLevel> levels, Equip eq) {
        // eq 参数保留给后续 optionLevel 扩展点；当前版本刻意不使用，避免误用 itemLevel。
        return levels.size();
    }
}
