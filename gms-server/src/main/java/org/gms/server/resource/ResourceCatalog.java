package org.gms.server.resource;

import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * 统一资源目录：把「客户端物理目录」「业务叫法」全部收敛到少数几个规范类型。
 * <p>
 * 设计裁决（共用资源）：一张图片只按 (规范类型, objectId) 存一份，落在
 * {@code static/game-assets/<规范类型>/<id>.png}。同一道具被装备栏、怪物爆物、NPC 商店、
 * 抽奖等多次引用时，仍是同一份文件——业务分类与客户端目录只是「视图/别名」，
 * 不参与存储键，避免同一 id 多份拷贝与名字/图标不一致。
 */
public enum ResourceCatalog {
    /** 所有道具（含现金/消耗/装备/特殊/安装/PET/坐骑）——共用一份 item 图。 */
    ITEM("item",
            Set.of("item", "cash", "consume", "eqp", "etc", "ins", "pet", "equip", "character"),
            List.of("Data/Character", "Data/Item"),
            List.of("cashshop", "drop", "npcshop", "gachapon", "inventory", "quest")),
    /** 怪物头像。 */
    MOB("mob",
            Set.of("mob", "monster", "mobs"),
            List.of("Data/Mob"),
            List.of("drop", "monsterManual", "informationSearch")),
    /** NPC 头像。 */
    NPC("npc",
            Set.of("npc", "npcs"),
            List.of("Data/Npc"),
            List.of("npcshop", "gachapon")),
    /** 技能图标。 */
    SKILL("skill",
            Set.of("skill", "skills"),
            List.of("Data/Skill"),
            List.of("skillScheme")),
    /** 地图图标。 */
    MAP("map",
            Set.of("map", "maps"),
            List.of("Data/Map"),
            List.of("map", "informationSearch")),
    /** 任务图标。 */
    QUEST("quest",
            Set.of("quest", "quests"),
            List.of("Data/Quest"),
            List.of("quest"));

    private final String id;
    private final Set<String> aliases;
    private final List<String> clientDirs;
    private final List<String> businesses;

    ResourceCatalog(String id, Set<String> aliases, List<String> clientDirs, List<String> businesses) {
        this.id = id;
        this.aliases = aliases;
        this.clientDirs = clientDirs;
        this.businesses = businesses;
    }

    public String id() {
        return id;
    }

    public Set<String> aliases() {
        return java.util.Collections.unmodifiableSet(aliases);
    }

    public List<String> clientDirs() {
        return java.util.List.copyOf(clientDirs);
    }

    public List<String> businesses() {
        return java.util.List.copyOf(businesses);
    }

    /**
     * 把任意叫法（规范类型 / 业务名 / 客户端目录名 / 带 {@code Data/} 前缀的路径）归一为规范类型。
     * 未知值原样小写返回，保持与历史 {@code SharedIconFiles.normalizeCategory} 的透传语义兼容。
     */
    public static String canonicalize(String raw) {
        if (raw == null || raw.isBlank()) {
            return ITEM.id;
        }
        String key = raw.trim().toLowerCase(Locale.ROOT).replace('\\', '/');
        // 去掉 .img/.png 后缀与路径前后多余的 /
        if (key.endsWith(".img") || key.endsWith(".png")) {
            key = key.substring(0, key.length() - 4);
        }
        while (key.startsWith("/")) {
            key = key.substring(1);
        }
        // 路径视图：Data/Character、Data/Item/Cash、Data/Mob 等——
        // 去掉开头的 Data 段，用第一个有意义的目录段做匹配，避免误归一成 "data"。
        if (key.contains("/")) {
            String[] parts = key.split("/");
            int start = (parts.length > 0 && "data".equals(parts[0])) ? 1 : 0;
            key = start < parts.length ? parts[start] : parts[0];
        }
        for (ResourceCatalog c : values()) {
            if (c.aliases.contains(key)) {
                return c.id;
            }
        }
        return key;
    }

    /** 按规范 id 找枚举；找不到返回 null。 */
    public static ResourceCatalog byId(String canonical) {
        String key = canonicalize(canonical);
        return Arrays.stream(values())
                .filter(c -> c.id.equals(key))
                .findFirst()
                .orElse(null);
    }

    /**
     * 列出可用资源类型视图。
     *
     * @param view canonical=规范类型 / client=客户端目录 / business=业务分类；其它值等同 canonical
     */
    public static List<java.util.Map<String, Object>> listView(String view) {
        String v = view == null ? "canonical" : view.trim().toLowerCase(Locale.ROOT);
        List<java.util.Map<String, Object>> out = new java.util.ArrayList<>();
        for (ResourceCatalog c : values()) {
            java.util.Map<String, Object> row = new java.util.LinkedHashMap<>();
            row.put("id", c.id);
            row.put("aliases", new LinkedHashSet<>(c.aliases));
            row.put("clientDirs", c.clientDirs);
            row.put("businesses", c.businesses);
            switch (v) {
                case "client" -> row.put("label", String.join(", ", c.clientDirs));
                case "business" -> row.put("label", String.join(", ", c.businesses));
                default -> row.put("label", c.id);
            }
            out.add(row);
        }
        return out;
    }
}
