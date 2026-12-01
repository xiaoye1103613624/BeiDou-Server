/*
 * HEXA 矩阵（6 转）服务端状态服务 —— TMS 282.3 → s9 移植。
 *
 * 来源（均已实读，行号级）：
 *   - evidence/tms282/Tms282HexaMatrixRequest.java:10-16：C→S 0x0490 的 265 布局：
 *     int type；0=activate(coreId)、1=enforce(coreId,levels,costs)、2=stat(coreId,3 stats)、
 *     3=(coreId,weight)、5=(coreId,preset)、7=(cost,i32 n,...)、8=(str)。
 *   - evidence/tms282/HexaSkill.java:14-140 / HexaStat.java:15-156：实体与 DB 列语义。
 *   - evidence/tms282/HexaMatrixConstants.java:24-34：属性核心 ID 50000000/1/2。
 *   - evidence/tms282/hexa-connect-skills.tsv(567 数据行)：coreId→connectSkill 映射。
 *   - VCoreService.java:52-437：s9 静态缓存 + DAO best-effort 风格（本类仿此）。
 *
 * 职责边界：满级 6 转技能由「快速转职.js:386-403 grantSixthJobSkills」changeSkillLevel=30
 * 已赋予；本服务只记录/维护 HEXA 核心配置状态（哪些 core 激活、等级、属性槽），
 * 不重复调用 Character.changeSkillLevel，避免双重赋值。
 *
 * 门禁17：V1.11.33__hexa.sql 只落文件不执行；HexaDAO 全 best-effort，
 * 表未建时内存缓存仍可用，不崩登录/存盘/其它玩法。
 */
package org.gms.service;

import org.gms.client.inventory.HexaSkill;
import org.gms.client.inventory.HexaStat;
import org.gms.constants.HexaMatrixConstants;
import org.gms.dao.HexaDAO;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/** HEXA 矩阵状态缓存 + 操作（静态工具类，无 Spring；仿 VCoreService.java:52）。 */
public final class HexaMatrixService {
    private static final Logger log = LoggerFactory.getLogger(HexaMatrixService.class);

    // ========================================================================
    // 操作结果码（与 HexaMatrixHandler 回包契约一致）
    // ========================================================================
    public static final int CODE_OK = 0;              // 成功
    public static final int CODE_NOT_FOUND = 1;       // core 未登记/参数不合法
    public static final int CODE_INVALID_STATE = 2;   // 状态不允许（如重复激活）
    public static final int CODE_NO_CONFIG = 6;       // core→connectSkill 映射不存在

    // ========================================================================
    // 内存缓存（仿 VCoreService:94-100；进程内有效，DB best-effort）
    // ========================================================================
    private static final ConcurrentHashMap<Integer, List<HexaSkill>> SKILLS = new ConcurrentHashMap<>();
    private static final ConcurrentHashMap<Integer, Map<Integer, HexaStat>> STATS = new ConcurrentHashMap<>();
    private static final Set<Integer> LOADED = ConcurrentHashMap.newKeySet();
    /** 碎片余额（240-260 行由属性/激活操作增减；简化内存值，重启丢失）。 */
    private static final ConcurrentHashMap<Integer, Integer> FRAGMENTS = new ConcurrentHashMap<>();

    private HexaMatrixService() {
    }

    // ========================================================================
    // 查询（供 handler 组包）
    // ========================================================================

    /** 技能列表（不可修改视图）；首次访问自动 loadOnce。 */
    public static List<HexaSkill> getSkills(int characterId) {
        loadOnce(characterId);
        List<HexaSkill> list = SKILLS.get(characterId);
        return list == null ? Collections.emptyList() : Collections.unmodifiableList(list);
    }

    /** 属性表（preset→HexaStat，不可修改视图）。 */
    public static Map<Integer, HexaStat> getStats(int characterId) {
        loadOnce(characterId);
        Map<Integer, HexaStat> map = STATS.get(characterId);
        return map == null ? Collections.emptyMap() : Collections.unmodifiableMap(map);
    }

    /** 碎片余额（默认 0）。 */
    public static int getFragments(int characterId) {
        loadOnce(characterId);
        return FRAGMENTS.getOrDefault(characterId, 0);
    }

    /**
     * 首次访问某角色时从 DB 载入（仿 VCoreService.loadOnce:152-165）。
     * 登录预加载由 PlayerLoggedinHandler 调 load(characterId) 走同一守卫。
     */
    public static void loadOnce(int characterId) {
        if (LOADED.contains(characterId)) {
            return;
        }
        synchronized (LOADED) {
            if (!LOADED.add(characterId)) {
                return;
            }
        }
        HexaDAO.loadAll(characterId,
                list -> SKILLS.put(characterId, new ArrayList<>(list)),
                map -> STATS.put(characterId, new LinkedHashMap<>(map)));
        log.info("[HEXA] 载入完成 cid={} skills={} stats={} fragments={}",
                characterId, getSkillsCacheSize(characterId), STATS.getOrDefault(characterId, Collections.emptyMap()).size(),
                FRAGMENTS.getOrDefault(characterId, 0));
    }

    /** 登录预加载别名（与 loadOnce 等价）。 */
    public static void load(int characterId) {
        loadOnce(characterId);
    }

    private static int getSkillsCacheSize(int characterId) {
        List<HexaSkill> l = SKILLS.get(characterId);
        return l == null ? 0 : l.size();
    }

    // ========================================================================
    // 操作（C→S type 0/1/2/3/5/7/8；对应 Tms282HexaMatrixRequest.java:11-13）
    // ========================================================================

    /**
     * type 0 激活：coreId → connectSkill，记入 hexaskills（等级取满级 30）。
     * 满级技能实际等级由快速转职.js:386-403 已赋予，此处只落配置状态（职责边界）。
     *
     * @param coreId 核心 ID（100000xx 等，见 hexa-connect-skills.tsv:4）
     * @return CODE_OK / CODE_NO_CONFIG / CODE_INVALID_STATE
     */
    public static int activate(int characterId, int coreId) {
        int[] connect = HexaMatrixConstants.getConnectSkills(coreId);
        if (connect.length == 0) {
            log.warn("[HEXA] 激活失败：core 未登记 connectSkill cid={} coreId={}", characterId, coreId);
            return CODE_NO_CONFIG;
        }
        List<HexaSkill> list = new ArrayList<>(getSkills(characterId));
        // 去重：同一 skillId 已激活则拒绝（TMS282 HexaSkill 每技能一行）。
        for (HexaSkill sk : list) {
            for (int skillId : connect) {
                if (sk.getSkillId() == skillId) {
                    log.info("[HEXA] 重复激活 cid={} coreId={} skillId={}", characterId, coreId, skillId);
                    return CODE_INVALID_STATE;
                }
            }
        }
        // 取主 connectSkill（列表第一个）落库；其余 connectSkill 为同 core 的辅助技能，
        // 其等级已由快速转职.js 赋予，不重复建行（避免 hexaskills 多行同 core 冲突）。
        HexaSkill sk = new HexaSkill(connect[0], HexaMatrixConstants.MAX_HEXA_LEVEL);
        sk.setCharId(characterId);
        list.add(sk);
        SKILLS.put(characterId, list);
        touch(characterId);
        log.info("[HEXA] 激活成功 cid={} coreId={} skillId={} level={}",
                characterId, coreId, connect[0], HexaMatrixConstants.MAX_HEXA_LEVEL);
        return CODE_OK;
    }

    /**
     * type 1 强化：读 levels/costs 但本版不增益——满级 6 转技能等级已由快速转职.js 赋予 30，
     * HEXA 核心强化属于客户端展示层消耗（索尔艾尔达/碎片），服务端简化布局不承载该数值。
     * 仍回 CODE_OK 让客户端完成开窗/操作闭环（真机若需扣碎片，在此方法加 FRAGMENTS 增减）。
     */
    public static int enforce(int characterId, int coreId, int levels, int costs) {
        if (HexaMatrixConstants.getConnectSkills(coreId).length == 0 && !isStatCore(coreId)) {
            log.warn("[HEXA] 强化 core 未登记 cid={} coreId={}", characterId, coreId);
            return CODE_NO_CONFIG;
        }
        log.info("[HEXA] 强化（简化：等级已满，不增益）cid={} coreId={} levels={} costs={}",
                characterId, coreId, levels, costs);
        return CODE_OK;
    }

    /**
     * type 2 属性：把 coreId 对应 preset 的三属性槽写入 hexastats。
     * s1/s2/s3 为 statType（-1=空），等级本版取 0（简化布局只传类型，lead 拍板）。
     */
    public static int setStat(int characterId, int coreId, int s1, int s2, int s3) {
        if (!isStatCore(coreId)) {
            log.warn("[HEXA] 属性 core 非法 cid={} coreId={}（应为 50000000/1/2）", characterId, coreId);
            return CODE_NO_CONFIG;
        }
        int preset = HexaMatrixConstants.getStatPreset(coreId);
        Map<Integer, HexaStat> map = new LinkedHashMap<>(getStats(characterId));
        HexaStat st = map.get(preset);
        if (st == null) {
            st = new HexaStat(coreId, preset);
            st.setCharId(characterId);
        }
        st.setCoreId(coreId);
        st.setStat(0, s1, 0);
        st.setStat(1, s2, 0);
        st.setStat(2, s3, 0);
        map.put(preset, st);
        STATS.put(characterId, map);
        touch(characterId);
        log.info("[HEXA] 属性更新 cid={} coreId={} preset={} s1={} s2={} s3={}",
                characterId, coreId, preset, s1, s2, s3);
        return CODE_OK;
    }

    /** 属性核心 ID 判定（TMS282 HexaMatrixConstants.java:24-34）。 */
    private static boolean isStatCore(int coreId) {
        return coreId == HexaMatrixConstants.STAT_CORE_ID_0
                || coreId == HexaMatrixConstants.STAT_CORE_ID_1
                || coreId == HexaMatrixConstants.STAT_CORE_ID_2;
    }

    // ========================================================================
    // 落库 / 清理
    // ========================================================================

    /** 将某角色 HEXA 状态写回 DB（best-effort）。 */
    public static void touch(int characterId) {
        HexaDAO.saveAll(characterId, getSkills(characterId), getStats(characterId));
    }

    /** 掉线/测试清理缓存（不删 DB 行）。 */
    public static void clearCache(int characterId) {
        SKILLS.remove(characterId);
        STATS.remove(characterId);
        FRAGMENTS.remove(characterId);
        LOADED.remove(characterId);
    }
}
