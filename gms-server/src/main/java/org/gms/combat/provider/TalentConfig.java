package org.gms.combat.provider;

import org.gms.combat.stat.CombatStatType;

/**
 * 天赋配置表（2026-11-29）：talentId × 等级 → (CombatStatType, 每级增量)。
 *
 * <p>对应冒险岛原生天赋树（初级/中级/高级）。本表覆盖"面板类"天赋——
 * 即能映射到现有 CombatStatType、经 TalentStatProvider → CombatStatResolver
 * 聚合进 CombatStatProfile、由 0x175 下发即可真实生效的项。
 *
 * <p>非面板类（逐病种抗性、元素抗性、HP上限、经验倍率、免疫死亡、减MP耗、
 * 贫血/流血、受伤转经验）不在本表，走各自独立通道（见 PLAN.md 阶段2）。
 *
 * <p>数值口径（2026-11-29 用户拍板）：底层 CombatStatModifier.value 是 int 百分比，
 * 支持最小 1% 粒度；天赋封装按每级 +10%，满级 10 级 = +100%。
 * 抗性/免疫类经 cap=100 封顶（满级即100%免疫），增伤类 ADDITIVE 不封顶可超100%。
 * 具体每级数值可在此表统一调整，不动 Provider/Resolver。
 */
public final class TalentConfig {
    private TalentConfig() {}

    /** 单条天赋的面板属性映射：talentId → 属性类型 + 每级增量（百分点点数）。 */
    public record Entry(CombatStatType type, int perLevel) {}

    // ---- 初级天赋 ----
    /** 物理强化：增加对普通怪物的固定物理伤害 → 总伤害% */
    public static final int T_PHYSICAL_BOOST = 1;
    /** 坚固意志：减少受到普通怪物的伤害 → 伤害减免% */
    public static final int T_STEADFAST = 2;
    /** 持强之道：增加暴击【概率】%（原图文字"增加对普通怪物出现暴击的概率"，2026-11-29 纠正：非暴伤） */
    public static final int T_STRONG_WILL = 3;
    /** 无视防御 */
    public static final int T_IGNORE_DEF = 4;
    /** 恋恋不忘：状态异常抗性 */
    public static final int T_ASR = 5;
    /** 虚弱抗性：状态异常抗性（叠加） */
    public static final int T_WEAK_RESIST = 6;
    /** 天然渴望：道具掉落率 */
    public static final int T_DROP = 7;
    /** 裂变：伤害% */
    public static final int T_RIFT = 8;

    public static Entry get(int talentId) {
        return switch (talentId) {
            // 2026-11-29 每级 +10%（满级10级=+100%），数值口径见类注释。
            case T_PHYSICAL_BOOST -> new Entry(CombatStatType.DAM_R, 10);
            case T_STEADFAST      -> new Entry(CombatStatType.DAMAGE_REDUCE, 10);
            case T_STRONG_WILL    -> new Entry(CombatStatType.CRIT_RATE, 10);  // 暴击概率%（纠正：原图是概率非伤害）
            case T_IGNORE_DEF     -> new Entry(CombatStatType.IGNORE_PDR, 10);
            case T_ASR            -> new Entry(CombatStatType.ASR_R, 10);
            case T_WEAK_RESIST    -> new Entry(CombatStatType.ASR_R, 10);
            case T_DROP           -> new Entry(CombatStatType.ITEM_DROP, 10);
            // 额外伤害：固定点数（非%），每级 +50 点，满级10级=500。与套装/潜能按 ADDITIVE 求总和。
            case T_EXTRA_DAMAGE   -> new Entry(CombatStatType.EXTRA_DAMAGE, 50);
            // 2026-11-29 抗性类天赋：进 CombatStatProfile.extras → 0x175 下发 → 面板显示真值。
            // 同时这些天赋在 giveDebuff/TakeDamageHandler 有对应概率判定，显示与生效同源。
            case T_BLOCK          -> new Entry(CombatStatType.BLOCK_RATE, 10);
            case T_STUN_IMMUNE    -> new Entry(CombatStatType.STUN_RESIST, 10);
            // 其余病种天赋(封印/黑暗/虚幻/魅惑)底图无对应标签位，只走 giveDebuff 概率判定，
            // 不塞进 extras 避免"张冠李戴"显示到错误的抗性格。
            // T_RIFT(裂变)不再是自身增伤(DAM_R)，改为独立分裂通道（见 AbstractDealDamageHandler），避免双算。
            default -> null;  // 其余非面板类天赋由独立通道处理
        };
    }

    // ---- 2026-11-29 阶段2-1：逐病种免疫天赋（原生天赋树"XX无效"）----
    // 这些天赋不走 CombatStatProfile/0x175（只在服务端 giveDebuff 判定），
    // 复用 Character.talentLevels 容器，零协议改动即可真实生效。
    /** 封印无效 → SEAL */
    public static final int T_SEAL_IMMUNE = 9;
    /** 黑暗无效 → DARKNESS */
    public static final int T_DARK_IMMUNE = 10;
    /** 虚幻无效 → CONFUSE（反向输入） */
    public static final int T_CONFUSE_IMMUNE = 11;
    /** 昏迷无效 → STUN */
    public static final int T_STUN_IMMUNE = 12;
    /** 魅惑无效 → SEDUCE */
    public static final int T_SEDUCE_IMMUNE = 13;

    // ---- 阶段2 非面板类天赋 ID ----
    /** 痛苦训练：受到的伤害转化为经验值（每级 10% 伤害为经验） */
    public static final int T_PAIN_TRAINING = 14;
    /** 体力强化/体能锻炼：增加最大 HP（每级 +2%） */
    public static final int T_HP_UP = 15;
    /** 灵感之力：增加最大 MP（每级 +2%） */
    public static final int T_MP_UP = 16;
    /** 死丽而生：一定概率免疫死亡（每级 10%） */
    public static final int T_DEATH_IMMUNE = 17;
    /** 精神焕发：经验获取倍率（每级 +10%） */
    public static final int T_SPIRIT = 18;
    /** 精神之甲：受伤按伤害比例反弹给攻击者（每级 10%） */
    public static final int T_SPIRIT_ARMOR = 19;
    /** 格挡率：概率格挡本次伤害（每级 10%） */
    public static final int T_BLOCK = 20;
    /** 魔力削弱：降低技能 MP 消耗（每级 10%） */
    public static final int T_MANA_DOWN = 21;
    /** 额外伤害：每次攻击追加一段固定伤害（每级 +N 点，非百分比；N 见 get() 的 Entry）。 */
    public static final int T_EXTRA_DAMAGE = 22;

    // ---- 裂变参数（2026-11-29，原生锚点 + 设计取值，见 PLAN.md）----
    /** 分裂半径 px：原生群攻 1001005 lv12 range=150、11001003 range=130 → 取 150 */
    public static final double RIFT_RADIUS = 150.0;
    /** 分裂目标数（含主目标）：原生群攻 mobCount=6 → 主目标外最多额外 5 只 */
    public static final int RIFT_TARGETS = 6;
    /** 分裂伤害比例：原生无"分裂一段"百分比字段，按设计每级10%、封顶50%（避免100%全分裂失衡） */
    public static int riftRatio(int level) {
        return Math.min(50, Math.max(0, level * 10));
    }

    /** talentId → 对应免疫的 Disease；非免疫天赋返回 null。用字符串避免跨包 import Disease。 */
    public static String immuneDiseaseName(int talentId) {
        return switch (talentId) {
            case T_SEAL_IMMUNE    -> "SEAL";
            case T_DARK_IMMUNE    -> "DARKNESS";
            case T_CONFUSE_IMMUNE -> "CONFUSE";
            case T_STUN_IMMUNE    -> "STUN";
            case T_SEDUCE_IMMUNE  -> "SEDUCE";
            default -> null;
        };
    }
}
