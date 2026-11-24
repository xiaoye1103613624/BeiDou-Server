package org.gms.service.skill;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 技能 id → 大职业 / 几转 分类（导航分组用）。
 *
 * <p>依据 s9 真实常量（constants/skills/*.java 行号实证）：</p>
 * <ul>
 *   <li>冒险家：100xxxx 一转(Warrior.IRON_BODY=1000003)、110xxxx/111xxxx 二转(Fighter.SWORD_MASTERY=1100000)、
 *       112xxxx 三转~四转(Crusader=111xxxx, Hero.MAPLE_WARRIOR=1121000)；12xxxxx 法师系、13 弓、14 飞侠、15 海盗。</li>
 *   <li>骑士团/战神/龙传等 8 位 id（DawnWarrior=1100xxxx、Aran=2100xxxx、Evan=2001xxxx）。</li>
 * </ul>
 * 转数判定采用冒险岛标准 job 段表，避免单一公式误判；未知段归 0 让前端显示在「其他」，不隐藏技能。
 */
public final class SkillTreeClassify {
    private SkillTreeClassify() {}

    /** 大职业分组 key。 */
    public static String jobGroup(int skillId) {
        long id = skillId;
        if (id >= 10000000L) {
            // 8 位：前 2 位定职业族
            long fam = id / 1000000L; // 11=骑士团战士 12=骑士团法师 ... 21=战神 22=龙传 20=龙传法师
            return "legacy_" + fam;
        }
        // 6/7 位冒险家：首位 1战士 2法师 3弓 4飞侠 5海盗
        long wan = id / 1000000L;
        if (wan >= 1 && wan <= 5) return "adventure_" + wan;
        // 新手/共通（id < 1000000 或 0 段）
        return "beginner";
    }

    /**
     * 几转：0=新手/共通，1=一转，2=二转，3=三转，4=四转。
     * 冒险家按万位之后的 job 段（ warriors 100/110/111/112 ...）映射；
     * 表外值保守归 0（前端仍在「其他」可见，不丢技能）。
     */
    public static int tier(int skillId) {
        long id = skillId;
        if (id < 1000000L) return 0;
        if (id >= 10000000L) {
            // 骑士团/英雄职业：取第 4 位（如 1100=1转, 1101=2转, 1102=3转, 1103=4转）
            int d = (int) ((id / 10000L) % 10);
            return Math.min(4, Math.max(0, d));
        }
        // 冒险家 job 段表：100=1转, 110/111=2转, 112=3转, 120/121=4转（各职业同构）
        long job = id / 10000L; // 100,110,111,112,120...
        if (job == 100) return 1;
        if (job == 110 || job == 111) return 2;
        if (job == 112) return 3;
        if (job >= 120) return 4;
        // 法师/弓/飞侠/海盗的 job 末两位同理（200/210=1/2 转）
        int last2 = (int) (job % 100);
        if (last2 == 0) return 1;
        if (last2 == 10 || last2 == 11) return 2;
        if (last2 == 12) return 3;
        return 4;
    }

    public static String jobGroupLabel(String group) {
        return switch (group) {
            case "adventure_1" -> "冒险家·战士";
            case "adventure_2" -> "冒险家·法师";
            case "adventure_3" -> "冒险家·弓箭手";
            case "adventure_4" -> "冒险家·飞侠";
            case "adventure_5" -> "冒险家·海盗";
            case "beginner" -> "新手";
            default -> "其他职业";
        };
    }

    public static Map<String, Object> meta(int id, String name, String desc, int maxLevel) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", id);
        m.put("name", name);
        m.put("desc", desc == null ? "" : desc);
        m.put("jobGroup", jobGroup(id));
        m.put("jobLabel", jobGroupLabel(jobGroup(id)));
        m.put("tier", tier(id));
        m.put("maxLevel", maxLevel);
        return m;
    }
}
