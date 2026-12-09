package org.gms.service.skill;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

/**
 * 技能 id → 大职业 / 几转 分类（技改方案技能树导航分组用）。
 *
 * <p>分类权威来源（禁止想象开发，逐条标注）：</p>
 * <ol>
 *   <li>083 职业常量 {@code constants/skills/*.java} + {@code client/Job.java:29-99}：1-4 转职业 id 段；</li>
 *   <li>{@code wz/Skill.wz/*.img.xml} 顶层分卷名：转数与职业团分卷；</li>
 *   <li><b>五转专属主动技</b>：{@code scripts-zh-CN/BeiDouSpecial/快速转职.js:318-335}
 *       （数据源 197 Etc.wz/VCore.img.xml CoreData(type=0, job."0") + Skill.wz common/maxLevel=25）；</li>
 *   <li><b>六转 HEXA</b>：{@code 快速转职.js:362-375}
 *       （数据源 TMS282.5 Etc/HexaCore.img + hexa-connect-skills.tsv，core_id→connectSkill）。</li>
 * </ol>
 *
 * <p>V 矩阵 id 结构实证（wz/Skill.wz/4000{0-5}.img.xml 顶层 id 前 6 位分布）：</p>
 * <ul>
 *   <li>{@code 40000.img}：boost 强化核心（100001xxx/101xxx/110xxx 等非 400 开头引用节点），
 *       按 {@code V1.11.44__vcore_initial_seed.sql:5-13} 是给主动技加成的核心，非职业技能；</li>
 *   <li>{@code 4000{1-5}.img}：五转主动技，id 形如 {@code 4000{卷}{职业码}xxx}，
 *       卷 1=战士系(400011)、2=法师系(400021)、3=弓系(400031)、4=飞侠系(400041)、5=海盗系(400051)；</li>
 *   <li>六转 HEXA：{@code {职业码}{1位分支}1500/150x}（如英雄 1141500、圣骑 1241504）。</li>
 * </ul>
 *
 * <p>诚实边界：五转 {@code 400011xxx} 段内 128 个技能无法从 id 细分到英雄/圣骑/黑骑
 * （三者专属技混在 4000110 段，见快速转职.js:322-324）。因此只有权威表登记的 52 个专属主动技
 * 精确归到具体职业，其余按职业大类（战士/法师/弓/飞侠/海盗）归类，标注「V矩阵·大类」，不臆造细分。</p>
 *
 * <p>修复记录（2026-12-08）：旧版用 {@code 40000→战士} 卷号映射把 665 个通用 boost 核心挂到战士名下
 * （截图"战士上百个五转"根因）；本版按 VCore 权威表重写。</p>
 */
public final class SkillTreeClassify {
    private SkillTreeClassify() {}

    // ===== 五转专属主动技（快速转职.js:322-335，每个职业 4 个，精确归职业）=====
    private static final Map<Integer, String> FIFTH_SKILL_JOB = new LinkedHashMap<>();
    static {
        // 冒险家·战士三系（job 112/122/132）
        putJob("hero",         400011001, 400011027, 400011073, 400011124);
        putJob("paladin",      400011003, 400011052, 400011072, 400011131);
        putJob("darkknight",   400011004, 400011054, 400011068, 400011047);
        // 冒险家·法师三系（job 212/222/232）
        putJob("fpArchMage",   400021001, 400021028, 400021066, 400021101);
        putJob("ilArchMage",   400021002, 400021030, 400021067, 400021094);
        putJob("bishop",       400021003, 400021032, 400021070, 400021086);
        // 冒险家·弓两系（job 312/322）
        putJob("bowmaster",    400031002, 400031020, 400031028, 400031053);
        putJob("marksman",     400031006, 400031015, 400031025, 400031055);
        // 冒险家·飞侠三系（job 412/422/434）
        putJob("nightLord",    400041001, 400041020, 400041038, 400041061);
        putJob("shadower",     400041002, 400041025, 400041039, 400041069);
        putJob("dualBlade",    400041006, 400041021, 400041042, 400041075);
        // 冒险家·海盗两系（job 512/522）
        putJob("buccaneer",    400051002, 400051015, 400051042, 400051070);
        putJob("corsair",      400051006, 400051021, 400051040, 400051073);
    }
    private static void putJob(String job, int... ids) {
        for (int id : ids) FIFTH_SKILL_JOB.put(id, job);
    }

    // ===== 六转 HEXA（快速转职.js:369-375，精确归职业）=====
    private static final Map<Integer, String> SIXTH_SKILL_JOB = new LinkedHashMap<>();
    static {
        putHexa("hero",         1141500, 1141502);
        putHexa("paladin",      1241500, 1241504);
        putHexa("darkknight",   1341500, 1341502);
        putHexa("fpArchMage",   2141500, 2141504);
        putHexa("ilArchMage",   2241500, 2241505);
        putHexa("bishop",       2341500, 2341507);
        putHexa("bowmaster",    3141500, 3141503);
        putHexa("marksman",     3241500, 3241502);
        putHexa("nightLord",    4141500, 4141503);
        putHexa("shadower",     4241500, 4241503);
        putHexa("dualBlade",    4361500, 4361504);
        putHexa("buccaneer",    5141500, 5141507);
        putHexa("corsair",      5241500, 5241503);
    }
    private static void putHexa(String job, int... ids) {
        for (int id : ids) SIXTH_SKILL_JOB.put(id, job);
    }

    /** 大职业分组 key。 */
    public static String jobGroup(int skillId) {
        long id = skillId & 0xFFFFFFFFL; // 无符号化，防 9 位 id 溢出为负

        // —— V 矩阵：先查权威专属表（五转 52 + 六转 26）——
        String fifth = FIFTH_SKILL_JOB.get(skillId);
        if (fifth != null) return fifth;
        String sixth = SIXTH_SKILL_JOB.get(skillId);
        if (sixth != null) return sixth;

        if (id >= 400000000L && id < 400060000L) {
            // 非专属 V 技能：boost 核心（40000.img 非400开头）独立组；
            // 主动技按 id 第6位职业大类归 v_*（无法细分到三职业，诚实标注）。
            long vol = (id / 10000L) % 10; // 400011xxx→1、400021xxx→2 ... 400051xxx→5
            return switch ((int) vol) {
                case 1 -> "v_warrior";
                case 2 -> "v_mage";
                case 3 -> "v_archer";
                case 4 -> "v_thief";
                case 5 -> "v_pirate";
                default -> "v_boost"; // 40000.img boost 强化核心（100001xxx 等）
            };
        }
        // 六转 HEXA 非专属（职业码+150x 但不在权威表）：按职业码前3位归大类
        if (id >= 10000000L && id <= 999999999L && (id % 10000L) >= 1500L && (id % 10000L) <= 1599L) {
            long jobCode = id / 10000L;
            if (jobCode >= 100 && jobCode < 200) return "v_warrior";
            if (jobCode >= 200 && jobCode < 300) return "v_mage";
            if (jobCode >= 300 && jobCode < 400) return "v_archer";
            if (jobCode >= 400 && jobCode < 500) return "v_thief";
            if (jobCode >= 500 && jobCode < 600) return "v_pirate";
        }

        if (id >= 91000000L && id < 92000000L) return "guild"; // 公会技能 9100xxxx（wz/9100.img.xml）

        if (id >= 10000000L && id < 100000000L) {
            // 8 位职业团：按前 4 位定族
            long fam = id / 10000L;
            return switch ((int) fam) {
                case 1100, 1110, 1111, 1112, 1114 -> "knights_warrior";
                case 1200, 1210, 1211, 1212, 1214 -> "knights_mage";
                case 1300, 1310, 1311, 1312, 1314 -> "knights_archer";
                case 1400, 1410, 1411, 1412, 1414 -> "knights_thief";
                case 1500, 1510, 1511, 1512, 1514, 1520, 1521, 1540, 1541, 1550, 1551 -> "knights_pirate";
                case 2310, 2314 -> "adventure_2";
                case 3110, 3114 -> "adventure_3";
                case 4110, 4114, 4120, 4121, 4124 -> "adventure_4";
                case 5110, 5114 -> "adventure_5";
                case 2200, 2201, 2210, 2211, 2212, 2213, 2214, 2215, 2216, 2217, 2218 -> "evan";
                default -> {
                    if (fam >= 2100 && fam < 2200) yield "aran";
                    if (fam >= 1000 && fam < 1100) yield "noblesse";
                    yield "legacy_" + (id / 1000000L);
                }
            };
        }
        long wan = id / 1000000L;
        if (wan == 9) return "gm";
        if (wan >= 1 && wan <= 5) return "adventure_" + wan;
        return "beginner";
    }

    /**
     * 几转：0=新手/共通，1-4=一至四转，5=五转，6=六转。
     */
    public static int tier(int skillId) {
        // 六转专属表优先（1141500 等）
        if (SIXTH_SKILL_JOB.containsKey(skillId)) return 6;
        long id = skillId & 0xFFFFFFFFL;

        if (id >= 400000000L && id < 400060000L) {
            long vol = (id / 10000L) % 10;
            if (vol == 0) return 0; // 40000.img boost 强化核心，无转数
            return 5;               // 40001~40005 五转主动技
        }
        // 六转 HEXA 非专属（xxx1500~xxx1599）
        if (id >= 10000000L && id <= 999999999L && (id % 10000L) >= 1500L && (id % 10000L) <= 1599L) return 6;

        if (id < 1000000L) return 0;
        long wan = id / 1000000L;
        if (wan == 9) return 0;
        if (id >= 10000000L && id < 100000000L) {
            if (id >= 91000000L && id < 92000000L) return 0;
            if (id < 11000000L) return 0;
            long vol = (id / 10000L) % 10;
            return switch ((int) vol) {
                case 0 -> 1;
                case 1 -> 2;
                case 2 -> 3;
                case 4, 8 -> 4;
                default -> 0;
            };
        }
        long job = id / 10000L;
        if (job == 100 || job == 200 || job == 300 || job == 400 || job == 500) return 1;
        if (job == 110 || job == 120 || job == 210 || job == 220 || job == 230
                || job == 310 || job == 320 || job == 410 || job == 420
                || job == 510 || job == 520) return 2;
        if (job == 111 || job == 121 || job == 211 || job == 221 || job == 231
                || job == 311 || job == 321 || job == 411 || job == 421
                || job == 511 || job == 521) return 3;
        if (job == 112 || job == 122 || job == 212 || job == 222 || job == 232
                || job == 312 || job == 322 || job == 412 || job == 422
                || job == 512 || job == 522) return 4;
        return 0;
    }

    public static String jobGroupLabel(String group) {
        return switch (group) {
            case "adventure_1" -> "冒险家·战士";
            case "adventure_2" -> "冒险家·法师";
            case "adventure_3" -> "冒险家·弓箭手";
            case "adventure_4" -> "冒险家·飞侠";
            case "adventure_5" -> "冒险家·海盗";
            case "hero" -> "英雄·五转";
            case "paladin" -> "圣骑士·五转";
            case "darkknight" -> "黑骑士·五转";
            case "fpArchMage" -> "火毒魔导·五转";
            case "ilArchMage" -> "冰雷魔导·五转";
            case "bishop" -> "主教·五转";
            case "bowmaster" -> "神射手·五转";
            case "marksman" -> "箭神·五转";
            case "nightLord" -> "隐士·五转";
            case "shadower" -> "侠盗·五转";
            case "dualBlade" -> "暗影双刀·五转";
            case "buccaneer" -> "冲锋队长·五转";
            case "corsair" -> "船长·五转";
            case "v_warrior" -> "V矩阵·战士系";
            case "v_mage" -> "V矩阵·法师系";
            case "v_archer" -> "V矩阵·弓系";
            case "v_thief" -> "V矩阵·飞侠系";
            case "v_pirate" -> "V矩阵·海盗系";
            case "v_boost" -> "V核心强化(boost)";
            case "knights_warrior" -> "骑士团·魂骑士";
            case "knights_mage" -> "骑士团·炎术士";
            case "knights_archer" -> "骑士团·风灵使者";
            case "knights_thief" -> "骑士团·夜行者";
            case "knights_pirate" -> "骑士团·奇袭者";
            case "aran" -> "战神";
            case "evan" -> "龙传";
            case "noblesse" -> "骑士团·新手";
            case "beginner" -> "新手";
            case "gm" -> "GM/管理员";
            case "guild" -> "公会技能";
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
