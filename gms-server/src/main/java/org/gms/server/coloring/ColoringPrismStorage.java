/*
 * ColoringPrismStorage — 七彩棱镜染色持久化（中文包）。
 *
 * 表 coloring_prism_dye（见 resources/db/extensions/coloring_prism_zh.sql，由运维手工执行）：
 *   inventoryitemid INT UNSIGNED PK, characterid, itemid, hue/sat/light FLOAT, updated_at。
 *
 * 降级策略（与本仓库 DailyCheckinStore 一致）：
 *   表未建 / SQL 异常时 tableUsable=false，内存 map 仍可工作，绝不让登录/进图抛异常。
 *   这样在未执行 DDL 的机器上也能联调协议，执行 DDL 后自动（重启）落到磁盘。
 *
 * 安全：本类只做 SELECT / INSERT ... ON DUPLICATE KEY UPDATE / DELETE，
 *       不建表、不改表（DDL 只在 .sql 脚本里，由用户自行执行）。
 */
package org.gms.server.coloring;

import org.gms.util.DatabaseConnection;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

public final class ColoringPrismStorage {
    private static final ColoringPrismStorage INSTANCE = new ColoringPrismStorage();

    // characterId -> (inventoryItemId -> dye)。内存镜像，读多写少。
    private final Map<Integer, Map<Long, ColoringPrismDye>> byChar = new ConcurrentHashMap<>();
    // 表是否可用；首次 SQL 失败后永久降级为纯内存（避免每次登录刷错误日志）。
    private volatile boolean tableUsable = true;

    private ColoringPrismStorage() {}

    public static ColoringPrismStorage get() {
        return INSTANCE;
    }

    /** 某角色全部染色（过滤近零），用于 DYE_LIST 登录同步。 */
    public List<ColoringPrismDye> loadByCharacter(int charId) {
        Map<Long, ColoringPrismDye> cached = byChar.get(charId);
        if (cached == null) {
            // 冷启动：尝试从库装载一次，再缓存。
            Map<Long, ColoringPrismDye> loaded = loadFromDb(charId);
            cached = byChar.computeIfAbsent(charId, k -> new ConcurrentHashMap<>());
            cached.putAll(loaded);
        }
        return visible(cached);
    }

    /** 写入/覆盖一条染色（内存立即生效，DB best-effort）。 */
    public void upsert(ColoringPrismDye dye) {
        byChar.computeIfAbsent(dye.characterId(), k -> new ConcurrentHashMap<>())
               .put(dye.inventoryItemId(), dye);
        if (dye.isNearZero()) {
            delete(dye.characterId(), dye.inventoryItemId());
            return;
        }
        if (!tableUsable) return;
        final String sql = "INSERT INTO coloring_prism_dye "
                + "(inventoryitemid, characterid, itemid, hue, sat, light) VALUES (?, ?, ?, ?, ?, ?) "
                + "ON DUPLICATE KEY UPDATE characterid=VALUES(characterid), itemid=VALUES(itemid), "
                + "hue=VALUES(hue), sat=VALUES(sat), light=VALUES(light)";
        try (Connection con = DatabaseConnection.getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setLong(1, dye.inventoryItemId());
            ps.setInt(2, dye.characterId());
            ps.setInt(3, dye.itemId());
            ps.setFloat(4, dye.hue());
            ps.setFloat(5, dye.sat());
            ps.setFloat(6, dye.light());
            ps.executeUpdate();
        } catch (SQLException e) {
            tableUsable = false;  // 表缺失/结构不符 → 降级为纯内存
        }
    }

    /** 按背包实例主键删除。 */
    public void delete(int charId, long inventoryItemId) {
        Map<Long, ColoringPrismDye> m = byChar.get(charId);
        if (m != null) m.remove(inventoryItemId);
        if (!tableUsable) return;
        try (Connection con = DatabaseConnection.getConnection();
             PreparedStatement ps = con.prepareStatement(
                     "DELETE FROM coloring_prism_dye WHERE inventoryitemid = ?")) {
            ps.setLong(1, inventoryItemId);
            ps.executeUpdate();
        } catch (SQLException e) {
            tableUsable = false;
        }
    }

    /** 按 (角色, 模板 itemId) 双删（指南 §3.5 CLEAR 双删口径）。 */
    public void deleteByCharacterAndItem(int charId, int itemId) {
        Map<Long, ColoringPrismDye> m = byChar.get(charId);
        if (m != null) {
            m.entrySet().removeIf(e -> e.getValue().itemId() == itemId);
        }
        if (!tableUsable) return;
        try (Connection con = DatabaseConnection.getConnection();
             PreparedStatement ps = con.prepareStatement(
                     "DELETE FROM coloring_prism_dye WHERE characterid = ? AND itemid = ?")) {
            ps.setInt(1, charId);
            ps.setInt(2, itemId);
            ps.executeUpdate();
        } catch (SQLException e) {
            tableUsable = false;
        }
    }

    /** 角色下线时丢弃内存镜像（下次登录从库重读）。 */
    public void clearCache(int charId) {
        byChar.remove(charId);
    }

    private Map<Long, ColoringPrismDye> loadFromDb(int charId) {
        Map<Long, ColoringPrismDye> out = new ConcurrentHashMap<>();
        if (!tableUsable) return out;
        try (Connection con = DatabaseConnection.getConnection();
             PreparedStatement ps = con.prepareStatement(
                     "SELECT inventoryitemid, itemid, hue, sat, light FROM coloring_prism_dye WHERE characterid = ?")) {
            ps.setInt(1, charId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    out.put(rs.getLong("inventoryitemid"), new ColoringPrismDye(
                            rs.getLong("inventoryitemid"), charId, rs.getInt("itemid"),
                            rs.getFloat("hue"), rs.getFloat("sat"), rs.getFloat("light")));
                }
            }
        } catch (SQLException e) {
            tableUsable = false;
        }
        return out;
    }

    private static List<ColoringPrismDye> visible(Map<Long, ColoringPrismDye> m) {
        List<ColoringPrismDye> out = new ArrayList<>();
        for (ColoringPrismDye d : m.values())
            if (!d.isNearZero()) out.add(d);
        return Collections.unmodifiableList(out);
    }
}
