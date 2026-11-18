package org.gms.server.setitem;

import lombok.extern.slf4j.Slf4j;
import org.gms.client.Character;
import org.gms.client.inventory.Inventory;
import org.gms.client.inventory.InventoryType;
import org.gms.client.inventory.Item;
import org.gms.dao.entity.SetItemDO;
import org.gms.dao.mapper.SetItemMapper;
import org.gms.manager.ServerManager;
import org.gms.net.server.Server;
import org.gms.net.server.world.World;
import org.gms.util.PacketCreator;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 套装管理器 — s9 版（2026-11-18），以 DB `xy_set_item` 为唯一权威。
 *
 * <p>照 xy 分支 SetItemManager 的「静态缓存 + reload」骨架，但去掉 s9 没有的
 * combat.stat 框架：战斗百分比用字符串 key 存在 SetBonus.combatStats。
 * 数据来自 SetItemMapper（MyBatis-Flex），启动/热更时全量读表并原子替换快照。
 */
@Slf4j
public final class SetItemManager {
    private static volatile Map<Integer, Integer> itemToSet = Collections.emptyMap();
    private static volatile Map<Integer, SetDefinition> setDefinitions = Collections.emptyMap();
    private static volatile boolean loaded = false;

    private SetItemManager() { }

    private static SetItemMapper mapper() {
        return ServerManager.getApplicationContext().getBean(SetItemMapper.class);
    }

    /** 启动/热更全量加载：读 DB → 构建两张不可变映射 → 原子替换。 */
    public static synchronized void reload() {
        Map<Integer, Integer> newItemToSet = new HashMap<>();
        Map<Integer, SetDefinition> newDefs = new HashMap<>();
        try {
            List<SetItemDO> rows = mapper().selectAll();
            for (SetItemDO row : rows) {
                if (row.getSetId() == null) continue;
                SetDefinition def = new SetDefinition();
                def.setId = row.getSetId();
                def.setName = row.getSetName() == null ? "Set " + row.getSetId() : row.getSetName();
                def.completeCount = row.getCompleteCount() == null ? 0 : row.getCompleteCount();
                def.enabled = row.getEnabled() == null || row.getEnabled() == 1;
                def.fromDb = true;

                if (row.getItemIds() != null && !row.getItemIds().isBlank()) {
                    for (String part : row.getItemIds().split(",")) {
                        try {
                            int itemId = Integer.parseInt(part.trim());
                            if (itemId > 0) def.itemIds.add(itemId);
                        } catch (NumberFormatException ignored) { }
                    }
                }
                if (row.getTiersJson() != null && !row.getTiersJson().isBlank()) {
                    SetTiersV2Parser.applyTiersJson(def, row.getTiersJson());
                }
                newDefs.put(def.setId, def);
                if (def.enabled) {
                    for (int itemId : def.itemIds) newItemToSet.put(itemId, def.setId);
                }
            }
            itemToSet = Collections.unmodifiableMap(newItemToSet);
            setDefinitions = Collections.unmodifiableMap(newDefs);
            loaded = true;
            log.info("[SetItem] loaded {} sets / {} item mappings from xy_set_item",
                    setDefinitions.size(), itemToSet.size());
        } catch (Exception e) {
            log.error("[SetItem] reload failed", e);
        }
        refreshOnlinePlayers();
    }

    public static void ensureLoaded() {
        if (!loaded) reload();
    }

    /** 热更新后刷新在线玩家：重算属性 + 重发套装展示包。 */
    private static void refreshOnlinePlayers() {
        Server server = Server.getInstance();
        if (server == null || server.getWorlds() == null) return;
        for (World world : server.getWorlds()) {
            if (world == null) continue;
            for (Character chr : world.getPlayerStorage().getAllCharacters()) {
                if (chr == null) continue;
                try {
                    chr.equipChanged();                 // 重算属性（内部会发套装包，见 Character 接线）
                    sendSetBonusPackets(chr);            // 再显式发一次展示文案，保证热更新即时可见
                } catch (Exception e) {
                    log.warn("[SetItem] refresh player {} failed: {}", chr.getName(), e.getMessage());
                }
            }
        }
    }

    public static int getSetId(int itemId) {
        return itemToSet.getOrDefault(itemId, 0);
    }

    public static boolean isSetEnabled(int setId) {
        SetDefinition def = setDefinitions.get(setId);
        return def != null && def.enabled;
    }

    public static SetDefinition getDefinition(int setId) {
        return setDefinitions.get(setId);
    }

    /** 套装包含的 itemIds（发包给客户端建立 item→set 映射）。 */
    public static java.util.Set<Integer> getItemIds(int setId) {
        SetDefinition def = setDefinitions.get(setId);
        return def == null ? null : java.util.Collections.unmodifiableSet(def.itemIds);
    }

    /** tier 加成键值（发包给客户端本地 SetItemData→CharStats 注入）。 */
    public static final class TierKV {
        public final int count;
        public final String statKey;
        public final int value;
        public TierKV(int count, String statKey, int value) {
            this.count = count; this.statKey = statKey; this.value = value;
        }
    }

    /**
     * 把 SetBonus 展开成客户端认识的 stat_key → value 列表。
     * key 与客户端 Player.cpp:141-164 严格对齐：
     * 固定数值用 EquipStat 名，damR→DAMAGE、bdR/nbdR→BOSS、ignoreMobpdpR/mdR→IGNOREDEF。
     */
    public static java.util.List<TierKV> getTierKVs(int setId) {
        SetDefinition def = setDefinitions.get(setId);
        if (def == null || def.tiers.isEmpty()) return null;
        java.util.List<TierKV> out = new java.util.ArrayList<>();
        for (java.util.Map.Entry<Integer, SetBonus> e : def.tiers.entrySet()) {
            int count = e.getKey();
            SetBonus b = e.getValue();
            if (b == null || !b.tierEnabled) continue;
            addKV(out, count, "STR", b.str); addKV(out, count, "DEX", b.dex);
            addKV(out, count, "INT", b.int_); addKV(out, count, "LUK", b.luk);
            addKV(out, count, "HP", b.mhp); addKV(out, count, "MP", b.mmp);
            addKV(out, count, "WATK", b.pad); addKV(out, count, "MAGIC", b.mad);
            addKV(out, count, "WDEF", b.pdd); addKV(out, count, "MDEF", b.mdd);
            addKV(out, count, "ACC", b.acc); addKV(out, count, "AVOID", b.eva);
            addKV(out, count, "SPEED", b.speed); addKV(out, count, "JUMP", b.jump);
            // 基础百分比（按裸属性）→ 客户端 add_percent 通道
            addKV(out, count, "HP_RATE", b.mhpR); addKV(out, count, "MP_RATE", b.mmpR);
            addKV(out, count, "STR_RATE", b.strR); addKV(out, count, "DEX_RATE", b.dexR);
            addKV(out, count, "INT_RATE", b.intR); addKV(out, count, "LUK_RATE", b.lukR);
            // 战斗百分比 → 客户端 Player.cpp 认识的 key
            addKV(out, count, "DAMAGE", b.combatStats.getOrDefault("damR", 0));
            addKV(out, count, "BOSS", b.combatStats.getOrDefault("bdR", 0)
                    + b.combatStats.getOrDefault("nbdR", 0));
            addKV(out, count, "IGNOREDEF", b.combatStats.getOrDefault("ignoreMobpdpR", 0)
                    + b.combatStats.getOrDefault("ignoreMobmdR", 0));
        }
        return out.isEmpty() ? null : out;
    }

    private static void addKV(java.util.List<TierKV> out, int count, String key, int value) {
        if (value != 0) out.add(new TierKV(count, key, value));
    }

    public static List<SetDefinition> listAllDefinitions() {
        List<SetDefinition> out = new ArrayList<>(setDefinitions.values());
        out.sort(Comparator.comparingInt(d -> d.setId));
        return out;
    }

    public static String itemIdsToCsv(SetDefinition def) {
        if (def == null || def.itemIds.isEmpty()) return "";
        List<Integer> ids = new ArrayList<>(def.itemIds);
        Collections.sort(ids);
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < ids.size(); i++) {
            if (i > 0) sb.append(',');
            sb.append(ids.get(i));
        }
        return sb.toString();
    }

    /** 按套装统计已穿件数（同 set 下同一 itemId 只计一次）。 */
    private static Map<Integer, Integer> countEquippedSets(Character chr) {
        Map<Integer, Integer> countMap = new HashMap<>();
        Map<Integer, Set<Integer>> seenBySet = new HashMap<>();
        Inventory equipped = chr.getInventory(InventoryType.EQUIPPED);
        if (equipped == null) return countMap;
        for (Item item : equipped.list()) {
            if (item == null) continue;
            int itemId = item.getItemId();
            int setId = getSetId(itemId);
            if (setId == 0) continue;
            Set<Integer> seen = seenBySet.computeIfAbsent(setId, k -> new HashSet<>());
            if (!seen.add(itemId)) continue;
            countMap.put(setId, countMap.getOrDefault(setId, 0) + 1);
        }
        return countMap;
    }

    /** 低档累加：合并所有「已启用 && 件数>=count」档位。 */
    public static SetBonus getBonusCumulative(int setId, int equipCount) {
        SetDefinition def = setDefinitions.get(setId);
        if (def == null || !def.enabled || equipCount <= 0) return null;
        SetBonus total = new SetBonus();
        List<Integer> counts = new ArrayList<>(def.tiers.keySet());
        Collections.sort(counts);
        boolean any = false;
        for (int need : counts) {
            if (equipCount < need) continue;
            SetBonus tier = def.tiers.get(need);
            if (tier == null || !tier.tierEnabled) continue;
            total.merge(tier);
            any = true;
        }
        return any ? total : null;
    }

    public static SetBonus getSetBonus(Character chr, int setId) {
        int count = countEquippedSets(chr).getOrDefault(setId, 0);
        return getBonusCumulative(setId, count);
    }

    /** 单套装汇总加成（供属性注入）。 */
    public static SetBonus getTotalSetBonus(Character chr) {
        SetBonus total = new SetBonus();
        for (Map.Entry<Integer, Integer> e : countEquippedSets(chr).entrySet()) {
            SetBonus b = getBonusCumulative(e.getKey(), e.getValue());
            if (b != null) total.merge(b);
        }
        return total;
    }

    /** 构造套装展示文案（服务端下发，客户端 0x176 显示）。 */
    public static String buildSetBonusText(Character chr, int setId) {
        if (!isSetEnabled(setId)) return "";
        SetDefinition def = setDefinitions.get(setId);
        if (def == null) return "";
        int count = countEquippedSets(chr).getOrDefault(setId, 0);
        SetBonus bonus = getSetBonus(chr, setId);
        StringBuilder sb = new StringBuilder();
        int need = def.completeCount > 0 ? def.completeCount : def.itemIds.size();
        sb.append(def.setName).append(" (").append(count).append('/').append(need).append(")");
        if (bonus != null) appendBonusLines(sb, bonus);
        return sb.toString().trim();
    }

    private static void appendBonusLines(StringBuilder sb, SetBonus b) {
        line(sb, "STR", b.str); line(sb, "DEX", b.dex);
        line(sb, "INT", b.int_); line(sb, "LUK", b.luk);
        line(sb, "HP", b.mhp); line(sb, "MP", b.mmp);
        line(sb, "攻击力", b.pad); line(sb, "魔法力", b.mad);
        line(sb, "防御力", b.pdd); line(sb, "魔法防御", b.mdd);
        line(sb, "命中", b.acc); line(sb, "回避", b.eva);
        line(sb, "移动速度", b.speed); line(sb, "跳跃力", b.jump);
        for (Map.Entry<String, Integer> e : b.combatStats.entrySet())
            line(sb, e.getKey(), e.getValue(), true);
    }

    private static void line(StringBuilder sb, String label, int value) { line(sb, label, value, false); }
    private static void line(StringBuilder sb, String label, int value, boolean percent) {
        if (value == 0) return;
        sb.append("\r\n").append(label).append(" : +").append(value);
        if (percent) sb.append('%');
    }

    /**
     * 对在线玩家发套装包（0x176）。
     * 2026-11-18 修正：不只发已穿戴套装——必须下发**所有启用套装的 itemIds 映射**，
     * 否则玩家「拿到但没穿」套装装备时，客户端 set_of(itemId)=0，hover 无面板。
     * 文案 text 只对当前已穿戴的套装生成；未穿戴的 text 为空，客户端仅建映射。
     */
    public static void sendSetBonusPackets(Character chr) {
        if (chr == null) return;
        Map<Integer, String> texts = new LinkedHashMap<>();
        for (SetDefinition def : setDefinitions.values()) {
            if (def == null || !def.enabled || def.itemIds.isEmpty()) continue;
            // 映射随 0x176 的 itemIds 下发（无论是否穿戴）。
            // 文案对所有套装都生成：未穿戴时 buildSetBonusText 返回「套装名 (0/N)」，
            // 让玩家「拿到但没穿」也能看到套装名与进度；已穿戴时含档位属性行。
            String text = buildSetBonusText(chr, def.setId);
            texts.put(def.setId, text == null ? "" : text);
        }
        chr.sendPacket(PacketCreator.setItemSkillBonusAll(texts));
    }
}
