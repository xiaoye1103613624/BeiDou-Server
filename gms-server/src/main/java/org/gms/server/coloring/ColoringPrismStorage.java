/*
 * ColoringPrismStorage — 七彩棱镜染色持久化（中文包）。
 *
 * 表 coloring_prism_dye（由 Flyway 迁移 resources/db/migration/V1.11.69__create_coloring_prism_dye.sql
 *   自动建表，启动即执行；旧注释所引 db/extensions/coloring_prism_zh.sql 从未落库，已废止）：
 *   inventoryitemid INT UNSIGNED PK, characterid, itemid, hue/sat/light FLOAT, updated_at。
 *
 * 降级策略（可恢复，2026-12-01 修复）：
 *   表未建 / SQL 异常时置 tableUsable=false，内存 map 仍工作，绝不抛异常。
 *   与旧实现不同：不再"一旦失败永久降级"——每次 DB 操作前对 !tableUsable 状态
 *   做一次轻量探活（probe），表建好后无需重启即可恢复落盘并记 INFO 恢复日志。
 *   失败仅记节流 WARN（不再静默），便于运维发现 DDL 未执行。
 *
 * 安全：本类只做 SELECT / INSERT ... ON DUPLICATE KEY UPDATE / DELETE，
 *       不建表、不改表（DDL 统一走 Flyway 迁移，由启动自动执行，不再依赖运维手工）。
 */
package org.gms.server.coloring;

import org.gms.util.DatabaseConnection;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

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
    private static final Logger log = LoggerFactory.getLogger(ColoringPrismStorage.class);
    private static final ColoringPrismStorage INSTANCE = new ColoringPrismStorage();

    // characterId -> (inventoryItemId -> dye)。内存镜像，读多写少。
    private final Map<Integer, Map<Long, ColoringPrismDye>> byChar = new ConcurrentHashMap<>();
    // 表是否可用：false 仅代表"上次操作失败"，不再永久降级。
    // 每次 DB 操作前对 !tableUsable 状态探活（probe），表恢复后无需重启即可落盘。
    private volatile boolean tableUsable = true;
    // WARN 节流：降级期间避免每次操作刷日志，但保留可观测性。
    private volatile long lastWarnMs = 0L;
    private static final long WARN_INTERVAL_MS = 60_000L;

    private ColoringPrismStorage() {}

    /**
     * DB 可用性闸门：tableUsable=true 直接放行；false 时轻量探活一次，
     * 成功则恢复（记 INFO）、失败则节流 WARN 并返回 false（内存仍生效）。
     */
    private boolean readyForDb(String op) {
        if (tableUsable) return true;
        try (Connection con = DatabaseConnection.getConnection();
             PreparedStatement ps = con.prepareStatement(
                     "SELECT 1 FROM coloring_prism_dye LIMIT 1");
             ResultSet rs = ps.executeQuery()) {
            tableUsable = true;
            log.info("[ColorPrism] DB table recovered, resuming persistence (op={})", op);
            return true;
        } catch (SQLException e) {
            long now = System.currentTimeMillis();
            if (now - lastWarnMs >= WARN_INTERVAL_MS) {
                lastWarnMs = now;
                log.warn("[ColorPrism] DB unavailable, memory-only degradation (op={}): {}",
                        op, e.getMessage());
            }
            return false;
        }
    }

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
        if (!readyForDb("upsert")) return;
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
            markDbDown("upsert", e);  // 表缺失/结构不符 → 内存生效，等待下次探活恢复
        }
    }

    /** 按背包实例主键删除。 */
    public void delete(int charId, long inventoryItemId) {
        Map<Long, ColoringPrismDye> m = byChar.get(charId);
        if (m != null) m.remove(inventoryItemId);
        if (!readyForDb("delete")) return;
        try (Connection con = DatabaseConnection.getConnection();
             PreparedStatement ps = con.prepareStatement(
                     "DELETE FROM coloring_prism_dye WHERE inventoryitemid = ?")) {
            ps.setLong(1, inventoryItemId);
            ps.executeUpdate();
        } catch (SQLException e) {
            markDbDown("delete", e);
        }
    }

    /** 按 (角色, 模板 itemId) 双删（指南 §3.5 CLEAR 双删口径）。 */
    public void deleteByCharacterAndItem(int charId, int itemId) {
        Map<Long, ColoringPrismDye> m = byChar.get(charId);
        if (m != null) {
            m.entrySet().removeIf(e -> e.getValue().itemId() == itemId);
        }
        if (!readyForDb("deleteByCharacterAndItem")) return;
        try (Connection con = DatabaseConnection.getConnection();
             PreparedStatement ps = con.prepareStatement(
                     "DELETE FROM coloring_prism_dye WHERE characterid = ? AND itemid = ?")) {
            ps.setInt(1, charId);
            ps.setInt(2, itemId);
            ps.executeUpdate();
        } catch (SQLException e) {
            markDbDown("deleteByCharacterAndItem", e);
        }
    }

    /**
     * 角色下线时丢弃内存镜像（下次登录从库重读）。
     * 注意（2026-12-01）：此处只清内存、不删 DB 行——若 downline 前最后一次 upsert
     * 因 DB 降级仅写入内存，clearCache 后该次染色将丢失且无法从库恢复。
     * 这是可接受的最终一致性取舍：降级期间本就不承诺持久化；DB 恢复后新写入会落盘。
     */
    public void clearCache(int charId) {
        byChar.remove(charId);
    }

    private Map<Long, ColoringPrismDye> loadFromDb(int charId) {
        Map<Long, ColoringPrismDye> out = new ConcurrentHashMap<>();
        if (!readyForDb("loadFromDb")) return out;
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
            markDbDown("loadFromDb", e);
        }
        return out;
    }

    /** 标记 DB 不可用（内存仍生效），并节流 WARN，等待下次 readyForDb 探活恢复。 */
    private void markDbDown(String op, SQLException e) {
        tableUsable = false;
        long now = System.currentTimeMillis();
        if (now - lastWarnMs >= WARN_INTERVAL_MS) {
            lastWarnMs = now;
            log.warn("[ColorPrism] DB write/read failed, memory-only degradation (op={}): {}",
                    op, e.getMessage());
        }
    }

    private static List<ColoringPrismDye> visible(Map<Long, ColoringPrismDye> m) {
        List<ColoringPrismDye> out = new ArrayList<>();
        for (ColoringPrismDye d : m.values())
            if (!d.isNearZero()) out.add(d);
        return Collections.unmodifiableList(out);
    }
}
