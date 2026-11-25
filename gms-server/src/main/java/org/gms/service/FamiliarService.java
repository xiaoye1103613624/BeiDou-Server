/*
 * 精灵/怪物收藏服务端数据层（197 TMS280 MonsterFamiliar / FamiliarCard → s9 移植）。
 *
 * 来源：197 的 MonsterFamiliar.java(309) / MonsterFamiliarObj.java(43) /
 *       inventory/FamiliarCard.java(136) / StructFamiliar.java(69) 字段与职责描述（任务书内嵌规格）。
 *       197 原始 .java 文件本机未找到（E:/project 全盘 + 三个服务端仓库 git 全分支均无），
 *       故配置数值为「按 197 规格重建的占位常量」，已逐条标注来源，拿到真源码后需校准。
 *
 * <p><b>核心简化（诚实标注，务必先读）</b>：
 * <ol>
 *   <li><b>Character 缓存 vs DB</b>：任务要求「不在 Character.java 加大改」，故精灵列表用
 *       {@code static ConcurrentHashMap<Integer, List<MonsterFamiliar>>} 按 characterId 缓存，
 *       而非挂在 Character 字段上。进程重启后缓存丢失；DDL 文件 V1.11.30 已备好但本服务
 *       <b>未接数据库读写</b>（load/save 留空且标注 TODO）。真上线需把 add/levelUp/setSummon/boost
 *       的落库接上，或按任务书备注在 Character 上加 {@code List<MonsterFamiliar> familiars}。</li>
 *   <li>实例 id 用进程内 AtomicInteger 分配；197 用持久 id，跨重启会重复（与第 1 条同源）。</li>
 *   <li>levelUp 的「消耗材料」按任务书约定为「消耗一种材料道具」：本版默认消耗
 *        {@link #LEVEL_UP_MATERIAL_ITEM_ID} 个数的 {@code #LEVEL_UP_MATERIAL_COUNT} 件，
 *       且只校验玩家背包数量 + 通过 InventoryManipulator.removeById 扣除；不带 197 的
 *       FamiliarCard 解码/复制/属性继承逻辑（s9 Item 无对应字段）。</li>
 *   <li>boost 的加成公式是重建占位：opt1+opt2+opt3+grade×level，见 MonsterFamiliar#getTotalBonus()。</li>
 * </ol>
 */
package org.gms.service;

import org.gms.client.Character;
import org.gms.client.Client;
import org.gms.client.inventory.InventoryType;
import org.gms.client.inventory.Item;
import org.gms.client.inventory.MonsterFamiliar;
import org.gms.client.inventory.manipulator.InventoryManipulator;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * 玩家精灵列表管理 + 升级/召唤/加成核心方法。
 *
 * <p>线程安全：缓存本身是 ConcurrentHashMap；单个玩家的 List 使用 copy-on-write 风格的
 * 新 ArrayList 替换（get 返回不可修改视图），避免读写时 ConcurrentModificationException。
 */
public final class FamiliarService {
    private static final Logger log = LoggerFactory.getLogger(FamiliarService.class);

    // ========================================================================
    // 配置类常量（标注来源）
    // ========================================================================
    /** 升级消耗材料道具 id（重建占位；197 FamiliarCard 作材料，s9 无该道具语义，取一个保留 id 待运营配置）。 */
    public static final int LEVEL_UP_MATERIAL_ITEM_ID = 0;
    /** 每次升级消耗数量（重建占位）。 */
    public static final int LEVEL_UP_MATERIAL_COUNT = 1;
    /** 玩家可持有的精灵数量上限（重建占位；197 StructFamiliar/FamiliarCard 无此常量，s9 自定）。 */
    public static final int MAX_FAMILIARS_PER_CHARACTER = 20;

    /** 精灵模板配置（197 StructFamiliar：familiar id → 名字/grade/skill/option/range）。当前仅放占位示例，需按 197 struct 表补全。 */
    private static final Map<Integer, StructFamiliar> CONFIG = Map.of(
            // familiarId -> StructFamiliar(名字, grade, skill, opt1, opt2, opt3, range)
            9300000, new StructFamiliar("示例精灵", (byte) 0, 0, 0, 0, 0, 0)
    );

    // ========================================================================
    // 内存缓存（简化：替代 Character 字段；进程内有效，重启丢失）
    // ========================================================================
    private static final ConcurrentHashMap<Integer, List<MonsterFamiliar>> CACHE = new ConcurrentHashMap<>();
    private static final AtomicInteger NEXT_ID = new AtomicInteger(1);

    private FamiliarService() {
    }

    /** 精灵模板配置（197 StructFamiliar 的 s9 精简版，值对象）。 */
    public record StructFamiliar(String name, byte grade, int skill,
                                 int option1, int option2, int option3, int range) {
    }

    // ========================================================================
    // 列表 / 查询
    // ========================================================================

    /** 取玩家精灵列表（不可修改视图，避免外部改动绕过 service）。 */
    public static List<MonsterFamiliar> getFamiliars(int characterId) {
        List<MonsterFamiliar> list = CACHE.get(characterId);
        if (list == null) {
            // TODO(简化)：此处应 loadFromDb(characterId)；当前只返回空列表。
            return Collections.emptyList();
        }
        return Collections.unmodifiableList(list);
    }

    /** 按实例 id 找精灵（找不到返回 null）。 */
    public static MonsterFamiliar findById(int characterId, int familiarId) {
        for (MonsterFamiliar f : getFamiliars(characterId)) {
            if (f.getId() == familiarId) {
                return f;
            }
        }
        return null;
    }

    /** 写回缓存（copy-on-write：复制后整体替换）。 */
    private static void store(int characterId, List<MonsterFamiliar> list) {
        CACHE.put(characterId, List.copyOf(list));
    }

    /**
     * 通知缓存「列表内对象的字段已被就地改动」（如 handler 先给精灵加经验再调 levelUp），
     * 重建不可修改视图，保持 getFamiliars 返回快照的一致性。
     * 注意：{@link List#copyOf} 是浅拷贝，对象引用共享，本方法只是重建视图壳，不复制实体本身。
     */
    public static void touch(int characterId) {
        List<MonsterFamiliar> list = CACHE.get(characterId);
        if (list != null) {
            store(characterId, new ArrayList<>(list));
        }
    }

    // ========================================================================
    // 核心方法
    // ========================================================================

    /**
     * 增加精灵：按模板 id 从 {@link #CONFIG} 取配置生成实例；配置缺失时用全默认字段。
     *
     * @return 新精灵实例；超过上限或参数非法返回 null
     * @param characterId 角色 id
     * @param familiarId  精灵模板 id（197 familiar）
     * @param name        昵称（空则用配置名）
     */
    public static MonsterFamiliar addFamiliar(int characterId, int familiarId, String name) {
        List<MonsterFamiliar> list = new ArrayList<>(getFamiliars(characterId));
        if (list.size() >= MAX_FAMILIARS_PER_CHARACTER) {
            log.warn("[精灵] 角色 {} 精灵数已达上限 {}，拒绝新增", characterId, MAX_FAMILIARS_PER_CHARACTER);
            return null;
        }
        StructFamiliar cfg = CONFIG.get(familiarId);
        MonsterFamiliar f = new MonsterFamiliar(NEXT_ID.getAndIncrement(), familiarId,
                (name == null || name.isEmpty()) ? (cfg == null ? "" : cfg.name()) : name);
        if (cfg != null) {
            f.setGrade(cfg.grade());
            f.setSkill(cfg.skill());
            f.setOption1(cfg.option1());
            f.setOption2(cfg.option2());
            f.setOption3(cfg.option3());
            f.setFh(cfg.range());
        }
        f.setIndex(list.size());
        list.add(f);
        store(characterId, list);
        // TODO(简化)：addFamiliar 落库（V1.11.30 familiars 表）未接；见类注释第 1 条。
        log.info("[精灵] 角色 {} 新增精灵 id={} familiar={} name={}", characterId, f.getId(), familiarId, f.getName());
        return f;
    }

    /**
     * 精灵升级：先校验未满级+经验达标，再消耗材料道具，最后扣经验并提升等级。
     *
     * <p>材料消耗走 s9 既有 {@link InventoryManipulator#removeById}（与 ItemFactory 风格一致），
     * 不做 197 FamiliarCard 的解码/属性继承。
     *
     * @param c          客户端（用于扣背包材料）
     * @param familiarId 精灵实例 id（197 MonsterFamiliar.id）
     * @return 0=成功；1=精灵不存在；2=等级已满；3=经验不足；4=材料不足
     */
    public static int levelUp(Client c, int familiarId) {
        if (c == null || c.getPlayer() == null) {
            return 1;
        }
        Character chr = c.getPlayer();
        MonsterFamiliar f = findById(chr.getId(), familiarId);
        if (f == null) {
            return 1;
        }
        if (f.getLevel() >= MonsterFamiliar.MAX_LEVEL) {
            return 2;
        }
        if (!f.canLevelUp()) {
            return 3;
        }
        Item mat = chr.getInventory(InventoryType.USE).findById(LEVEL_UP_MATERIAL_ITEM_ID);
        int have = mat == null ? 0 : mat.getQuantity();
        if (have < LEVEL_UP_MATERIAL_COUNT) {
            return 4;
        }
        InventoryManipulator.removeById(c, InventoryType.USE, LEVEL_UP_MATERIAL_ITEM_ID,
                LEVEL_UP_MATERIAL_COUNT, false, true);
        f.levelUpInternal();
        // 写回缓存（属性就地变更后重建不可修改视图，保持 store 语义一致）。
        store(chr.getId(), new ArrayList<>(getFamiliars(chr.getId())));
        // TODO(简化)：levelUp 落库未接；见类注释第 1 条。
        log.info("[精灵] 角色 {} 精灵 id={} 升级至 level={}", chr.getId(), familiarId, f.getLevel());
        return 0;
    }

    /**
     * 召唤切换：把目标精灵设为召唤态，同角色其它精灵取消召唤（互斥）。
     *
     * @return true=切换成功；false=精灵不存在
     */
    public static boolean setSummon(int characterId, int familiarId) {
        MonsterFamiliar target = findById(characterId, familiarId);
        if (target == null) {
            return false;
        }
        List<MonsterFamiliar> list = new ArrayList<>(getFamiliars(characterId));
        for (MonsterFamiliar f : list) {
            f.setSummon(f == target ? (byte) 1 : (byte) 0);
        }
        store(characterId, list);
        // TODO(简化)：summon 状态落库未接；见类注释第 1 条。
        log.info("[精灵] 角色 {} 切换召唤 id={}", characterId, familiarId);
        return true;
    }

    /** 取消所有召唤（mode 1 传 0 时调用，便于客户端切换回「不召唤」态）。 */
    public static void clearSummon(int characterId) {
        List<MonsterFamiliar> list = new ArrayList<>(getFamiliars(characterId));
        for (MonsterFamiliar f : list) {
            f.setSummon((byte) 0);
        }
        store(characterId, list);
    }

    /**
     * 加成计算（197 加成方法的重建版）：opt1+opt2+opt3+grade×level。
     * 供 handler / 未来属性同步调用；当前协议骨架不下发加成字段。
     */
    public static int boost(MonsterFamiliar f) {
        if (f == null) {
            return 0;
        }
        return f.getTotalBonus();
    }
}
