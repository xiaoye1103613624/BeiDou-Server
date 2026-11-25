/*
 * 公会技能服务端数据层 —— 197 TMS280 → s9 移植（任务 1/5，服务端数据层 + 协议骨架）。
 *
 * 197 证据（只读参考，均已实读，行号对应 197 源）：
 *   - src/handling/world/guild/MapleGuild.java:27
 *       private final Map<Integer, MapleGuildSkill> guildSkills;  // 公会→技能 map
 *   - src/handling/world/guild/MapleGuild.java:214
 *       SELECT * FROM guildskills WHERE guildid = ?               // DB 读取
 *   - src/handling/world/guild/MapleGuild.java:486-500
 *       DELETE + INSERT INTO guildskills(`guildid`,`skillid`,`level`,`timestamp`,`purchaser`)
 *                                   VALUES(?,?,?,?,?)             // DB 写回
 *   - src/handling/world/guild/MapleGuild.java:219
 *       if (skillId < 91000000) { ... }                           // 技能 id 合法性校验
 *   - src/handling/world/guild/MapleGuild.java:1246-1269 purchaseSkill：
 *       effect.getReqGuildLevel() > guild.level 或 effect.level <= 当前级 → 拒绝；
 *       period <= 0 → timestamp=-1，否则 currentTimeMillis + period*60000
 *   - src/handling/world/guild/MapleGuildSkill.java:8-12（21 行文件）
 *       skillID / purchaser / activator / timestamp / level
 *   - src/handling/channel/handler/GuildHandler.java:473（REC_GUILD_SKLILL_PURCHASED）
 *       skill == null || skill.getId() < 91000000 → 拒绝
 *   - src/tools/packet/GuildPacket.java:110-117（技能列表下发字段顺序）与 :160-173（购买广播）
 *
 * <p><b>核心简化（诚实标注，务必先读）</b>：
 * <ol>
 *   <li><b>缓存非 DB</b>：按任务要求用 static ConcurrentHashMap&lt;guildId, Map&lt;skillId, GuildSkillInfo&gt;&gt;
 *       缓存，<b>未接 DatabaseConnection 实时读写</b>；DDL V1.11.34__guild_skills.sql 只落文件不执行。
 *       进程重启后数据丢失；真上线需补 DAO（DB 字段见 SQL 文件）。</li>
 *   <li><b>技能表重建</b>：197 的有效技能来自 SkillFactory + Skill 的 WZ/Skill 模板（reqGuildLevel/maxLevel/
 *       period 由技能效果决定），s9 移植不解析 WZ，此处 {@link #KNOWN_SKILLS} 仅是为联调准备的
 *       <b>重建占位模板</b>（以 91000000 起的连续 id 示例），真实技能 id/满级/等级/时间需按客户端
 *       公会技能 UI 实际 id 校准后再填入。</li>
 *   <li><b>权限/消耗简化</b>：197 购买走 GuildHandler REC_GUILD_SKLILL_PURCHASED，有公会等级/skill 模板
 *       等级/period 校验（MapleGuild.java:1246-1268），本版仅做 isGuildSkill(id) 校验 + 满级校验，
 *       GP 消耗/公会等级门槛/激活(activator) 均 TODO，不在此服务实现。</li>
 *   <li><b>字段简化</b>：197 MapleGuildSkill 有 activator 字段（:10），本 record 按任务书仅保留
 *           skillId/level/timestamp/purchaser 四项。</li>
 * </ol>
 * </p>
 */
package org.gms.service;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 公会技能缓存服务（静态工具类，无 Spring 依赖；进程内有效，未接 DB）。
 * 线程安全：外层 ConcurrentHashMap；内层 Map 用 TreeMap 保证 skillId 升序，
 * 写入采用 copy-on-write 风格替换引用，get 返回不可修改快照，避免并发迭代异常。
 */
public final class GuildSkillService {
    /** 公会技能 ID 下限，197 MapleGuild.java:219 / GuildHandler.java:473 原值。 */
    public static final int MIN_GUILD_SKILL_ID = 91000000;

    // 结果码（与 GuildSkillHandler / GUILD_SKILL_RESULT.code 契约一致）
    public static final int CODE_OK = 0;             // 成功
    public static final int CODE_NO_PERMISSION = 1;  // 权限不足
    public static final int CODE_NO_POINTS = 2;      // 积分不足（GP，197 由 GuildHandler 处理；本移植保留码位）
    public static final int CODE_MAX_LEVEL = 3;      // 已满级

    /**
     * 公会技能模板列表（<b>重建占位，非 197 真值</b>）。
     * 197 的技能 id/最大等级/持续时间来自 SkillFactory + WZ 技能模板（reqGuildLevel / maxLevel / period，
     * 见 MapleGuild.java:1246-1268），本移植不含 WZ 解析，这里给出 91000001/91000002 两个示例 id
     * 与 maxLevel=5 占位；拿到客户端公会技能 UI 的真实 id 表后须整体替换。
     */
    public static final Map<Integer, Integer> KNOWN_SKILLS = Collections.unmodifiableMap(new LinkedHashMap<>() {{
        put(91000001, 5); // 重建占位：示例技能1（满级 5）
        put(91000002, 5); // 重建占位：示例技能2（满级 5）
    }});

    /** 单次升级等级步长（197 GuildHandler.java:471 读 byte level 增量，这里升级固定 +1）。 */
    private static final int LEVEL_STEP = 1;

    /** 公会 id → (skillId → 技能信息) 进程内缓存（简化：未接 DB，重启丢失）。 */
    private static final ConcurrentHashMap<Integer, Map<Integer, GuildSkillInfo>> CACHE = new ConcurrentHashMap<>();

    private GuildSkillService() {
    }

    /** 单条公会技能信息：skillId / level / timestamp / purchaser（197 MapleGuildSkill 的 4 字段子集）。 */
    public record GuildSkillInfo(int skillId, int level, long timestamp, String purchaser) {
    }

    /**
     * 公会技能 id 合法性校验：skillId &gt;= 91000000（197 MapleGuild.java:219 原值）。
     * 注意：197 GuildHandler.java:473 额外要求 SkillFactory.getSkill(id)!=null，
     * s9 无等价 WZ 查询，本移植不做该校验（简化点 3）。
     */
    public static boolean isGuildSkill(int skillId) {
        return skillId >= MIN_GUILD_SKILL_ID;
    }

    /** 取公会已购技能列表（按 skillId 升序、不可修改；重启后为空，TODO loadFromDb）。 */
    public static List<GuildSkillInfo> getSkills(int guildId) {
        Map<Integer, GuildSkillInfo> skills = CACHE.get(guildId);
        if (skills == null || skills.isEmpty()) {
            return Collections.emptyList();
        }
        return Collections.unmodifiableList(new ArrayList<>(skills.values()));
    }

    /**
     * 购买技能（新建一条，level 取模板最高级；197 MapleGuild.java:1251-1255 新购时
     * ourSkill=new MapleGuildSkill(skillId, effect.level, ...)）。
     *
     * @return 结果码 CODE_OK / CODE_MAX_LEVEL / CODE_NO_PERMISSION（非公会技能 id）
     */
    public static int purchaseSkill(int guildId, int skillId, String purchaser) {
        if (!isGuildSkill(skillId)) {
            return CODE_NO_PERMISSION;
        }
        Integer maxLevel = KNOWN_SKILLS.get(skillId);
        if (maxLevel == null) {
            // 简化：模板表未配置视为“不存在/不可用”，以权限不足码回给客户端（见类注释简化点 2）。
            return CODE_NO_PERMISSION;
        }
        // copy-on-write：与 levelUpSkill 统一走 compute，避免旧 map 引用写入导致更新丢失。
        long timestamp = -1L; // 197 MapleGuild.java:1261-1263：period<=0 → timestamp=-1（本移植无 period 表，统一 -1）
        int[] code = {CODE_OK};
        CACHE.compute(guildId, (gid, old) -> {
            Map<Integer, GuildSkillInfo> map = old == null ? new TreeMap<>() : new TreeMap<>(old);
            GuildSkillInfo existing = map.get(skillId);
            if (existing != null && existing.level() >= maxLevel) {
                code[0] = CODE_MAX_LEVEL;
                return old == null ? map : old;
            }
            map.put(skillId, new GuildSkillInfo(skillId, maxLevel, timestamp,
                    purchaser == null ? "" : purchaser));
            return map;
        });
        return code[0];
    }

    /**
     * 升级技能（+1 级，上限取 {@link #KNOWN_SKILLS}；197 GuildHandler.java:476-481
     * newLevel = getSkillLevel + level，超 maxLevel 拒绝；MapleGuild.java:1256-1260 更新 level）。
     *
     * @return 结果码 CODE_OK / CODE_MAX_LEVEL / CODE_NO_PERMISSION（非公会技能或未购买）
     */
    public static int levelUpSkill(int guildId, int skillId) {
        if (!isGuildSkill(skillId)) {
            return CODE_NO_PERMISSION;
        }
        Integer maxLevel = KNOWN_SKILLS.get(skillId);
        if (maxLevel == null) {
            return CODE_NO_PERMISSION;
        }
        // copy-on-write：compute 内返回新的不可修改 TreeMap，读线程持有的旧快照不受影响。
        int[] code = {CODE_OK};
        CACHE.compute(guildId, (gid, old) -> {
            Map<Integer, GuildSkillInfo> map = old == null ? new TreeMap<>() : new TreeMap<>(old);
            GuildSkillInfo cur = map.get(skillId);
            if (cur == null || cur.level() >= maxLevel) {
                code[0] = cur == null ? CODE_NO_PERMISSION : CODE_MAX_LEVEL;
                return old == null ? map : old;
            }
            map.put(skillId, new GuildSkillInfo(skillId, cur.level() + LEVEL_STEP,
                    cur.timestamp(), cur.purchaser()));
            return map;
        });
        return code[0];
    }

    /** 取单技能等级（未购买返回 0，对齐 197 MapleGuild.java:1190-1195 getSkillLevel）。 */
    public static int getSkillLevel(int guildId, int skillId) {
        Map<Integer, GuildSkillInfo> skills = CACHE.get(guildId);
        if (skills == null) {
            return 0;
        }
        GuildSkillInfo info = skills.get(skillId);
        return info == null ? 0 : info.level();
    }
}
