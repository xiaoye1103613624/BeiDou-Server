/*
 * 神秘之力 / 奥术之力（Arcane Force / Authentic Force）服务端数据层
 * —— 197 TMS280 → s9 移植（2026-11-25）。
 *
 * 证据来源（197 只读参考，由任务书给定；本机未找到 197 源码/配置文件，故未逐字复验）：
 *   - config/arcaneforce.properties（GBK，实测）：arc=10 / attribute=100 / admin.full=true
 *   - src/server/console/groups/setting/ArcaneForceConfigGroup.java:16-18：三个配置键
 *     arc / attribute / admin.full
 *   - src/client/MapleUnionInfo.java 等：arcaneForce 字段（玩家属性）
 *   - 192 客户端 UIArcaneForce.img(ArcEquip) / UIAuthenticForce.img(AutEquip)：装备面板展示
 *     （UI 由另一个 agent 负责，本类不碰客户端）
 *
 * <p><b>公式来自 197 极简配置</b>：197 的 arcaneforce.properties 只有 arc/attribute 两个数值，
 * 没有等级→属性的成长曲线表。本移植把「每级 +ARC_PER_LEVEL 神秘之力 / +ATTRIBUTE_PER_LEVEL
 * 额外属性」直接当作唯一公式（见 levelUpForce）。真实 197 若还有 WZ 配置曲线，待补证据再校准。
 *
 * <p><b>2026-12-02 更新（PLAN-ARCANE 全套接入）</b>：
 * <ol>
 *   <li><b>DB 持久化已接</b>：新增 {@link #load(int)} / {@link #save(int)} 接 {@code ArcaneForceDAO}
 *       （V1.11.40 migration 的 character_force 扩列）。登录由 PlayerLoggedinHandler 调 load，
 *       升级/解锁后即时 save。DAO 为 best-effort：表未建/连接失败只 WARN，缓存仍可用，不崩主链路。</li>
 *   <li><b>神秘徽章 6 槽解锁</b>：unlockMask(bit0..5=槽1..6/wire70..75) + progress(guage 进度)
 *       + levelGate(门槛等级快照，默认 200) 按参考图 + 官方 ArcEquip 机制设计（本端扩展，非原生照搬）。
 *       200 级门只作用于「徽章槽解锁/穿戴」，不碰原神秘/奥术之力 mode 0/1/2 升级路径（零回归）。</li>
 *   <li><b>服务端二次校验</b>：不信任客户端，{@link #unlockSlot(int, int, int)} 在服务端读 Character
 *       getLevel() 比对门槛；Provider 提供地图进入校验入口（见 ArcaneForceProvider）。</li>
 *   <li><b>Force Atom 特效排除</b>：197 MapleForce.java 是 Force Atom 技能特效实体
 *       （oid/矩形/坐标），不是本数值系统；本次移植明确排除技能动画范畴。</li>
 *   <li><b>admin.full=true 未实现</b>：197 配置项仅登记为常量，本移植无管理员全满逻辑。</li>
 * </ol>
 */
package org.gms.service;

import org.gms.dao.ArcaneForceDAO;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 神秘/奥术之力缓存 + 升级方法（静态工具类，无 Spring 依赖）。
 *
 * <p>线程安全：ConcurrentHashMap 存两个 {@code Map<Integer,Integer>} 计数器；
 * add 用 {@link Map#merge} 原子累加，免锁且不会丢更新。
 */
public final class ArcaneForceService {
    private static final Logger log = LoggerFactory.getLogger(ArcaneForceService.class);

    // ========================================================================
    // 配置常量（来自 197 config/arcaneforce.properties / ArcaneForceConfigGroup.java:16-18）
    // ========================================================================
    /** 197 key=arc：每级增加的神秘之力（Arcane Force）。 */
    public static final int ARC_PER_LEVEL = 10;
    /** 197 key=attribute：每级增加的额外属性（本移植记为奥术之力增长）。 */
    public static final int ATTRIBUTE_PER_LEVEL = 100;
    /** 197 key=admin.full（管理员全满开关；本移植仅登记常量，未实现，见类注释）。 */
    public static final boolean ADMIN_FULL = true;
    /** 玩家属性字段名（197 MapleUnionInfo.arcaneForce）；s9 缓存键名沿用。 */
    public static final String FIELD_ARCANE_FORCE = "arcaneForce";
    /** 玩家属性字段名（197 Authentic Force 对称字段）；s9 缓存键名沿用。 */
    public static final String FIELD_AUTHENTIC_FORCE = "authenticForce";

    /** 角色类型：升级神秘之力（mode 1）。 */
    public static final int TYPE_ARCANE = 1;
    /** 角色类型：升级奥术之力（mode 2）。 */
    public static final int TYPE_AUTHENTIC = 2;

    // 进程内缓存（主存储；DB 由 ArcaneForceDAO 双向同步，登录 load / 升级 save）
    private static final Map<Integer, Integer> ARCANE_FORCE = new ConcurrentHashMap<>();
    private static final Map<Integer, Integer> AUTHENTIC_FORCE = new ConcurrentHashMap<>();
    // 等级缓存：升级次数即等级（197 极简配置下每级固定增量，见 levelUpForce）
    private static final Map<Integer, Integer> ARCANE_LEVEL = new ConcurrentHashMap<>();
    private static final Map<Integer, Integer> AUTHENTIC_LEVEL = new ConcurrentHashMap<>();

    // 神秘徽章 6 槽解锁状态（2026-12-02 PLAN-ARCANE 扩展）
    /** bit0..bit5 = 槽1..6（wire 70..75）；0=锁 1=解锁。 */
    private static final Map<Integer, Integer> MYSTIC_UNLOCK_MASK = new ConcurrentHashMap<>();
    /** 解锁进度（对应客户端 guage）。 */
    private static final Map<Integer, Integer> MYSTIC_PROGRESS = new ConcurrentHashMap<>();
    /** 门槛等级快照（默认 200；DB 可配 0 关闭门控，便于运营回滚）。 */
    private static final Map<Integer, Integer> MYSTIC_LEVEL_GATE = new ConcurrentHashMap<>();
    /** 已 load 标记：避免每次 get 都查库；登录预加载与首次访问共用守卫（仿 HexaMatrixService.loadOnce）。 */
    private static final Set<Integer> LOADED = ConcurrentHashMap.newKeySet();

    /** 默认门槛等级（与 V1.11.41 mysticLevelGate DEFAULT 200 对齐）。 */
    public static final int DEFAULT_LEVEL_GATE = 200;
    /** 神秘徽章槽位数。 */
    public static final int MYSTIC_SLOT_COUNT = 6;

    private ArcaneForceService() {}

    // ========================================================================
    // DB 持久化（2026-12-02 PLAN-ARCANE；best-effort，表未建不崩主链路）
    // ========================================================================

    /**
     * 首次访问/登录预加载：从 DB 灌入全部缓存（含神秘徽章解锁状态）。
     * 表不存在/连接失败时 DAO 返回 null，缓存保持默认（锁 6 槽 + 200 门）。
     */
    public static void load(int cid) {
        if (LOADED.contains(cid)) {
            return;
        }
        synchronized (LOADED) {
            if (!LOADED.add(cid)) {
                return;
            }
        }
        ArcaneForceDAO.ForceRow row = ArcaneForceDAO.load(cid);
        if (row == null) {
            log.info("[神秘之力] DB 无记录/表未建，使用默认缓存 cid={}", cid);
            return;
        }
        ARCANE_FORCE.put(cid, row.arcaneForce());
        AUTHENTIC_FORCE.put(cid, row.authenticForce());
        ARCANE_LEVEL.put(cid, row.arcaneLevel());
        AUTHENTIC_LEVEL.put(cid, row.authenticLevel());
        MYSTIC_UNLOCK_MASK.put(cid, row.mysticUnlockMask());
        MYSTIC_PROGRESS.put(cid, row.mysticProgress());
        MYSTIC_LEVEL_GATE.put(cid, row.mysticLevelGate());
        log.info("[神秘之力] 载入完成 cid={} arc={} aut={} mask={} gate={}",
                cid, row.arcaneForce(), row.authenticForce(), row.mysticUnlockMask(), row.mysticLevelGate());
    }

    /** 全量落地当前缓存到 DB（升级/解锁后即时调用）。 */
    public static void save(int cid) {
        load(cid); // 保证缓存已就绪
        ArcaneForceDAO.save(cid, new ArcaneForceDAO.ForceRow(
                getArcaneForce(cid),
                getAuthenticForce(cid),
                getArcaneLevel(cid),
                getAuthenticLevel(cid),
                getUnlockMask(cid),
                getProgress(cid),
                getLevelGate(cid)));
    }

    /** 取角色神秘之力；无记录时 0。 */
    public static int getArcaneForce(int cid) {
        return ARCANE_FORCE.getOrDefault(cid, 0);
    }

    /** 增加神秘之力（amount 可为负，用于扣减；下限钳到 0）。 */
    public static int addArcaneForce(int cid, int amount) {
        int next = ARCANE_FORCE.merge(cid, amount, Integer::sum);
        if (next < 0) {
            next = ARCANE_FORCE.compute(cid, (k, v) -> 0);
        }
        log.debug("[神秘之力] cid={} delta={} current={}", cid, amount, next);
        return next;
    }

    /** 取角色奥术之力；无记录时 0。 */
    public static int getAuthenticForce(int cid) {
        return AUTHENTIC_FORCE.getOrDefault(cid, 0);
    }

    /** 增加奥术之力（amount 可为负，用于扣减；下限钳到 0）。 */
    public static int addAuthenticForce(int cid, int amount) {
        int next = AUTHENTIC_FORCE.merge(cid, amount, Integer::sum);
        if (next < 0) {
            next = AUTHENTIC_FORCE.compute(cid, (k, v) -> 0);
        }
        log.debug("[奥术之力] cid={} delta={} current={}", cid, amount, next);
        return next;
    }

    /**
     * 升级指定类型的力量：神秘之力 +{@link #ARC_PER_LEVEL} / 奥术之力 +{@link #ATTRIBUTE_PER_LEVEL}。
     *
     * @param cid  角色 id
     * @param type {@link #TYPE_ARCANE} 或 {@link #TYPE_AUTHENTIC}
     * @return 升级后的该类型数值；未知 type 返回 -1（不改动任何缓存）
     */
    public static int levelUpForce(int cid, int type) {
        load(cid); // 确保缓存已从 DB 灌入（幂等守卫）
        int result = switch (type) {
            case TYPE_ARCANE -> {
                ARCANE_LEVEL.merge(cid, 1, Integer::sum);
                yield addArcaneForce(cid, ARC_PER_LEVEL);
            }
            case TYPE_AUTHENTIC -> {
                AUTHENTIC_LEVEL.merge(cid, 1, Integer::sum);
                yield addAuthenticForce(cid, ATTRIBUTE_PER_LEVEL);
            }
            default -> -1;
        };
        if (result >= 0) {
            save(cid); // 数值逻辑不变，仅即时落地（V1.11.41；失败 DAO 内 WARN 降级）
        }
        return result;
    }

    /** 神秘之力等级（升级次数）；供回包 arcaneLevel 使用。 */
    public static int getArcaneLevel(int cid) {
        return ARCANE_LEVEL.getOrDefault(cid, 0);
    }

    /** 奥术之力等级（升级次数）；供回包 authenticLevel 使用。 */
    public static int getAuthenticLevel(int cid) {
        return AUTHENTIC_LEVEL.getOrDefault(cid, 0);
    }

    // ========================================================================
    // 神秘徽章 6 槽解锁（2026-12-02 PLAN-ARCANE；本端扩展，200 级门 + 官方 guage 机制）
    // ========================================================================

    /** 解锁位掩码（bit0..5=槽1..6）。 */
    public static int getUnlockMask(int cid) {
        load(cid);
        return MYSTIC_UNLOCK_MASK.getOrDefault(cid, 0);
    }

    /** 指定槽是否已解锁（slot 1..6）。 */
    public static boolean isSlotUnlocked(int cid, int slot) {
        if (slot < 1 || slot > MYSTIC_SLOT_COUNT) {
            return false;
        }
        return (getUnlockMask(cid) & (1 << (slot - 1))) != 0;
    }

    /** 解锁进度（guage）。 */
    public static int getProgress(int cid) {
        load(cid);
        return MYSTIC_PROGRESS.getOrDefault(cid, 0);
    }

    /** 门槛等级（默认 200；DB 配 0 关闭门控）。 */
    public static int getLevelGate(int cid) {
        load(cid);
        return MYSTIC_LEVEL_GATE.getOrDefault(cid, DEFAULT_LEVEL_GATE);
    }

    /**
     * 服务端二次校验：角色等级是否达到门槛。不信任客户端。
     *
     * @param level 角色等级（Handler 从 Character.getLevel() 取）
     * @return true=达门槛或门控关闭
     */
    public static boolean meetsLevelGate(int cid, int level) {
        int gate = getLevelGate(cid);
        return gate <= 0 || level >= gate;
    }

    /**
     * 解锁结果码（与客户端约定）。
     */
    public static final int UNLOCK_OK = 0;
    public static final int UNLOCK_LOW_LEVEL = 1;   // 等级不足
    public static final int UNLOCK_BAD_SLOT = 2;    // 槽位越界
    public static final int UNLOCK_ALREADY = 3;     // 已解锁

    /**
     * 解锁一个徽章槽：服务端读等级二次校验 200 门，通过后置 bit 并落地。
     *
     * @param cid  角色 id
     * @param slot 槽位 1..6（对应 wire 70..75）
     * @param level 角色等级（Character.getLevel()，服务端权威）
     * @return {@link #UNLOCK_OK} / {@link #UNLOCK_LOW_LEVEL} / {@link #UNLOCK_BAD_SLOT} / {@link #UNLOCK_ALREADY}
     */
    public static int unlockSlot(int cid, int slot, int level) {
        load(cid);
        if (slot < 1 || slot > MYSTIC_SLOT_COUNT) {
            return UNLOCK_BAD_SLOT;
        }
        if (!meetsLevelGate(cid, level)) {
            log.info("[神秘徽章] 解锁被等级门拦截 cid={} slot={} level={} gate={}",
                    cid, slot, level, getLevelGate(cid));
            return UNLOCK_LOW_LEVEL;
        }
        int mask = getUnlockMask(cid);
        int bit = 1 << (slot - 1);
        if ((mask & bit) != 0) {
            return UNLOCK_ALREADY;
        }
        MYSTIC_UNLOCK_MASK.put(cid, mask | bit);
        save(cid);
        log.info("[神秘徽章] 槽解锁成功 cid={} slot={} mask={}", cid, slot, mask | bit);
        return UNLOCK_OK;
    }

    /** 推进解锁进度（guage），上限 6 格；供后续解锁材料/条件扩展调用。 */
    public static int advanceProgress(int cid, int delta) {
        load(cid);
        int next = Math.max(0, Math.min(MYSTIC_SLOT_COUNT, getProgress(cid) + delta));
        MYSTIC_PROGRESS.put(cid, next);
        save(cid);
        return next;
    }
}
