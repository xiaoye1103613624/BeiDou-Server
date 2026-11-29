package org.gms.combat.stat;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * 按 {@link CombatStatType.StackRule} 把多条 Modifier 聚合为不可变 Profile。
 * 零值与 EMPTY 短路体现"属性驱动"：没有来源就不产生乘区。
 */
public final class CombatStatResolver {
    private final CombatStatCaps caps;

    public CombatStatResolver() {
        this(CombatStatCaps.defaults());
    }

    public CombatStatResolver(CombatStatCaps caps) {
        this.caps = caps;
    }

    public CombatStatProfile resolve(List<CombatStatModifier> modifiers) {
        if (modifiers == null || modifiers.isEmpty()) {
            return CombatStatProfile.EMPTY;
        }

        Map<CombatStatType, Integer> additive = new EnumMap<>(CombatStatType.class);
        List<Integer> finalSources = new ArrayList<>();
        List<Integer> ignorePdrSources = new ArrayList<>();
        List<Integer> ignoreMdrSources = new ArrayList<>();

        for (CombatStatModifier mod : modifiers) {
            if (mod == null || mod.type() == null || mod.value() == 0) {
                continue;
            }
            switch (mod.type().getStackRule()) {
                case MULTIPLICATIVE -> finalSources.add(mod.value());
                case MULTIPLICATIVE_IGNORE -> {
                    if (mod.type() == CombatStatType.IGNORE_PDR) {
                        ignorePdrSources.add(mod.value());
                    } else if (mod.type() == CombatStatType.IGNORE_MDR) {
                        ignoreMdrSources.add(mod.value());
                    }
                }
                case ADDITIVE, ADDITIVE_CAP -> additive.merge(mod.type(), mod.value(), Integer::sum);
            }
        }

        // 官方规则：无视防御各来源豁免连乘 100-100×Π(1-vi/100)，再 clamp 到 cap。
        int ignorePDR = clamp(computeIgnore(ignorePdrSources), CombatStatType.IGNORE_PDR);
        int ignoreMDR = clamp(computeIgnore(ignoreMdrSources), CombatStatType.IGNORE_MDR);
        int critRate = clamp(additive.getOrDefault(CombatStatType.CRIT_RATE, 0), CombatStatType.CRIT_RATE);

        double finalMul = CombatStatProfile.computeFinalDamageMultiplier(finalSources);

        return new CombatStatProfile(
                additive.getOrDefault(CombatStatType.DAM_R, 0),
                additive.getOrDefault(CombatStatType.BOSS_DAM_R, 0),
                additive.getOrDefault(CombatStatType.NORMAL_DAM_R, 0),
                finalSources,
                ignorePDR,
                ignoreMDR,
                critRate,
                additive.getOrDefault(CombatStatType.CRIT_DAM, 0),
                finalMul,
                additive.getOrDefault(CombatStatType.PAD_R, 0),
                additive.getOrDefault(CombatStatType.MAD_R, 0),
                // 1B：0x175 尾部 5 项——潜能 incAsrR/ignoreDAMr/incRewardProp/incMesoProp 已接真，
                // buffTime 暂无 option 来源（默认 0，不臆造）。
                clamp(additive.getOrDefault(CombatStatType.ASR_R, 0), CombatStatType.ASR_R),
                clamp(additive.getOrDefault(CombatStatType.DAMAGE_REDUCE, 0), CombatStatType.DAMAGE_REDUCE),
                additive.getOrDefault(CombatStatType.ITEM_DROP, 0),
                additive.getOrDefault(CombatStatType.MESO_DROP, 0),
                additive.getOrDefault(CombatStatType.BUFF_TIME, 0),
                buildExtras(additive),
                // 2026-11-29：额外伤害固定值（三来源 ADDITIVE 累加总和），
                // 绝不进 clamp/buildExtras（cap=0 会被夹成0），直出 getOrDefault。
                additive.getOrDefault(CombatStatType.EXTRA_DAMAGE, 0)
        );
    }

    /** 2026-11-29：0x175 尾部扩展 13 字段，顺序与客户端 CombatPanelStats/CommonHandlers 强一致。 */
    private static final CombatStatType[] EXTRA_TYPES = {
            CombatStatType.FIRE_RESIST, CombatStatType.ICE_RESIST,
            CombatStatType.LIGHTNING_RESIST, CombatStatType.HOLY_RESIST,
            CombatStatType.BLOCK_RATE,
            CombatStatType.POISON_RESIST, CombatStatType.BLIND_RESIST,
            CombatStatType.STUN_RESIST, CombatStatType.CURSE_RESIST,
            CombatStatType.BLEED_RESIST, CombatStatType.IGNITE_RESIST,
            CombatStatType.SLOW_RESIST, CombatStatType.SHOCK_RESIST
    };

    private static int[] buildExtras(Map<CombatStatType, Integer> additive) {
        int[] extras = new int[CombatStatProfile.EXTRAS_LEN];
        for (int i = 0; i < EXTRA_TYPES.length; i++) {
            // 内联 clamp（静态上下文）：抗性类 defaultCap=100，且 live 无 GameConfig 覆盖，取 min(0..cap)。
            int cap = EXTRA_TYPES[i].getDefaultCap();
            int v = additive.getOrDefault(EXTRA_TYPES[i], 0);
            extras[i] = cap > 0 ? Math.max(0, Math.min(v, cap)) : Math.max(0, v);
        }
        return extras;
    }

    /** 无视防御官方叠加：100 - 100×Π(1 - vi/100)，vi 为各来源百分比（0..100+）。 */
    private static int computeIgnore(List<Integer> sources) {
        if (sources == null || sources.isEmpty()) {
            return 0;
        }
        double remaining = 1.0;
        for (int v : sources) {
            double fraction = Math.max(0.0, Math.min(1.0, v / 100.0));
            remaining *= (1.0 - fraction);
        }
        return (int) Math.round((1.0 - remaining) * 100.0);
    }

    private int clamp(int value, CombatStatType type) {
        int cap = caps.capOf(type);
        return Math.max(0, Math.min(value, cap));
    }
}
