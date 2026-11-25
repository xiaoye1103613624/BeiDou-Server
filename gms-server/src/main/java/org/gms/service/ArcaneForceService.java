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
 * <p><b>诚实边界（简化清单）</b>：
 * <ol>
 *   <li><b>缓存非 DB</b>：按任务要求用 static ConcurrentHashMap 按角色 id 缓存；DDL
 *       V1.11.33__arcane_force.sql 只落文件不执行，本服务<b>未接数据库读写</b>（load/save 留 TODO），
 *       进程重启后数据丢失。</li>
 *   <li><b>未挂 Character</b>：不往 s9 Character 加字段，数值只在内存缓存中；真上线需补 DAO
 *       或挂到 Character 并在登录/下线时 load/save。</li>
 *   <li><b>地图门槛未接</b>：神秘之力在 197 是地图进入门槛（Arcane Force 门槛值），
 *       ArcaneForceProvider 明确不产伤害 Modifier；门槛校验调用点尚未接入（见该 Provider 注释）。</li>
 *   <li><b>Force Atom 特效排除</b>：197 MapleForce.java 是 Force Atom 技能特效实体
 *       （oid/矩形/坐标），不是本数值系统；本次移植明确排除技能动画范畴。</li>
 *   <li><b>admin.full=true 未实现</b>：197 配置项仅登记为常量，本移植无管理员全满逻辑。</li>
 * </ol>
 */
package org.gms.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.Map;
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

    // 进程内缓存（简化：替代 Character 字段 / DB；重启丢失，TODO 接 DAO）
    private static final Map<Integer, Integer> ARCANE_FORCE = new ConcurrentHashMap<>();
    private static final Map<Integer, Integer> AUTHENTIC_FORCE = new ConcurrentHashMap<>();
    // 等级缓存：升级次数即等级（197 极简配置下每级固定增量，见 levelUpForce）
    private static final Map<Integer, Integer> ARCANE_LEVEL = new ConcurrentHashMap<>();
    private static final Map<Integer, Integer> AUTHENTIC_LEVEL = new ConcurrentHashMap<>();

    private ArcaneForceService() {}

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
        return switch (type) {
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
    }

    /** 神秘之力等级（升级次数）；供回包 arcaneLevel 使用。 */
    public static int getArcaneLevel(int cid) {
        return ARCANE_LEVEL.getOrDefault(cid, 0);
    }

    /** 奥术之力等级（升级次数）；供回包 authenticLevel 使用。 */
    public static int getAuthenticLevel(int cid) {
        return AUTHENTIC_LEVEL.getOrDefault(cid, 0);
    }
}
