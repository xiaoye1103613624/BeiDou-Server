package org.gms.service;

import lombok.AllArgsConstructor;
import org.gms.util.DatabaseConnection;
import org.gms.util.I18nUtil;
import org.springframework.stereotype.Service;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** 组队副本(PQ)管理服务：类型列表/每日次数/掉落配置/审计查询（2026-12-08）。 */
@Service
@AllArgsConstructor
public class PartyQuestService {
    private static final DateTimeFormatter DTF = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss.SSS");

    /** 写进入/完成审计（静态入口，供 Expedition/遗留 PQ 代码调用）。 */
    public static void logVisit(int worldId, int channelId, String pqType, int cid, String name,
                                String eventType, long durationMs, String detail) {
        String sql = "insert into pq_visit_log (world_id, channel_id, pq_type, character_id, character_name, "
                + "event_type, duration_ms, detail, event_at) values (?,?,?,?,?,?,?,?,now())";
        try (Connection con = DatabaseConnection.getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setInt(1, worldId); ps.setInt(2, channelId); ps.setString(3, pqType);
            ps.setInt(4, cid); ps.setString(5, name); ps.setString(6, eventType);
            ps.setLong(7, durationMs); ps.setString(8, detail == null ? "" : detail);
            ps.executeUpdate();
        } catch (SQLException e) { /* 审计非关键路径 */ }
    }

    /** 本端 PQ 类型（6个PQ类 + 5个借Expedition框架的PQ），中文名 + 是否Boss + 地图。 */
    private static final String[][] PQ_TYPES = {
            {"CWKPQ", "女神塔", "610030100", "内瑟回廊", "1"},
            {"SHOWA", "昭和村", "801040100", "诡梦的终结", "1"},
            {"ARIANT", "阿里安特竞技场", "980010000", "竞技场等候室", "1"},
            {"ARIANT1", "阿里安特竞技场1", "980010101", "第一次竞技场", "1"},
            {"ARIANT2", "阿里安特竞技场2", "980010101", "第一次竞技场", "1"},
            {"CPQ", "怪物嘉年华", "", "", "0"},
            {"PYRAMID", "金字塔", "", "", "0"},
            {"GPQ", "家族组队任务", "", "", "0"},
            {"LPQ", "洛比塔组队任务", "", "", "0"},
            {"WPQ", "仙女组队任务", "", "", "0"},
            {"EPQ", "艾琳组队任务", "", "", "0"},
    };

    public List<Map<String, Object>> getTypes() {
        List<Map<String, Object>> out = new ArrayList<>();
        for (String[] d : PQ_TYPES) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("type", d[0]);
            m.put("nameZh", d[1]);
            m.put("mapId", d[2].isEmpty() ? null : d[2]);
            m.put("mapName", d[3]);
            m.put("hasBoss", Boolean.parseBoolean(d[4]));
            // 合并 pq_config 的每日次数/开关（缺配置默认0=不限、enabled=1）
            int[] cfg = configOf(d[0]);
            m.put("dailyLimit", cfg[0]);
            m.put("enabled", cfg[1] == 1);
            out.add(m);
        }
        return out;
    }

    private int[] configOf(String type) {
        int[] def = new int[]{0, 1};
        try (Connection con = DatabaseConnection.getConnection();
             PreparedStatement ps = con.prepareStatement("select daily_limit, enabled from pq_config where pq_type=?")) {
            ps.setString(1, type);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) { def[0] = rs.getInt(1); def[1] = rs.getInt(2); }
            }
        } catch (SQLException e) { /* 配置表缺失时返回默认 */ }
        return def;
    }

    public boolean setConfig(String type, int dailyLimit, boolean enabled, String operator, String remark) {
        if (type == null || dailyLimit < 0) return false;
        String sql = "insert into pq_config (pq_type, daily_limit, enabled, remark) values (?,?,?,?) "
                + "on duplicate key update daily_limit=values(daily_limit), enabled=values(enabled), remark=values(remark)";
        try (Connection con = DatabaseConnection.getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setString(1, type); ps.setInt(2, dailyLimit); ps.setInt(3, enabled ? 1 : 0); ps.setString(4, remark);
            ps.executeUpdate();
        } catch (SQLException e) { throw new RuntimeException("pq config save failed", e); }
        logOp(operator, "SET_CONFIG", type, "limit=" + dailyLimit + ", enabled=" + enabled);
        return true;
    }

    /** PQ进入次数是否超限（供游戏侧调用；当前PQ无强制入口，配置默认0=不限，行为不变）。 */
    public boolean canEnter(int cid, String pqType) {
        int limit = configOf(pqType)[0];
        if (limit <= 0) return true;
        int used = countToday(cid, pqType);
        return used < limit;
    }

    private int countToday(int cid, String pqType) {
        try (Connection con = DatabaseConnection.getConnection();
             PreparedStatement ps = con.prepareStatement("select count(*) from pq_visit_log where character_id=? and pq_type=? and event_type='ENTER' and event_at>=curdate()")) {
            ps.setInt(1, cid); ps.setString(2, pqType);
            try (ResultSet rs = ps.executeQuery()) { return rs.next() ? rs.getInt(1) : 0; }
        } catch (SQLException e) { return 0; }
    }

    public List<Map<String, Object>> queryVisits(String pqType, Integer cid, String name, String eventType,
                                                  String from, String to, int offset, int limit) {
        StringBuilder where = new StringBuilder(" where 1=1 ");
        List<Object> args = new ArrayList<>();
        if (pqType != null && !pqType.isEmpty()) { where.append(" and pq_type=? "); args.add(pqType); }
        if (cid != null && cid > 0) { where.append(" and character_id=? "); args.add(cid); }
        if (name != null && !name.isEmpty()) { where.append(" and character_name like ? "); args.add("%" + name + "%"); }
        if (eventType != null && !eventType.isEmpty()) { where.append(" and event_type=? "); args.add(eventType); }
        if (from != null && !from.isEmpty()) { where.append(" and event_at>=? "); args.add(from); }
        if (to != null && !to.isEmpty()) { where.append(" and event_at<=? "); args.add(to); }
        String sql = "select * from pq_visit_log " + where + " order by event_at desc limit ?,?";
        args.add(offset); args.add(limit);
        List<Map<String, Object>> out = new ArrayList<>();
        try (Connection con = DatabaseConnection.getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {
            for (int i = 0; i < args.size(); i++) ps.setObject(i + 1, args.get(i));
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    Map<String, Object> m = new LinkedHashMap<>();
                    m.put("id", rs.getLong("id")); m.put("worldId", rs.getInt("world_id"));
                    m.put("channelId", rs.getInt("channel_id")); m.put("pqType", rs.getString("pq_type"));
                    m.put("characterId", rs.getInt("character_id")); m.put("characterName", rs.getString("character_name"));
                    m.put("eventType", rs.getString("event_type")); m.put("durationMs", rs.getLong("duration_ms"));
                    m.put("detail", rs.getString("detail")); m.put("eventAt", rs.getTimestamp("event_at"));
                    out.add(m);
                }
            }
        } catch (SQLException e) { throw new RuntimeException("pq visit query failed", e); }
        return out;
    }

    public List<Map<String, Object>> queryRewards(String pqType) {
        String sql = "select * from pq_reward_config " + (pqType != null && !pqType.isEmpty() ? "where pq_type=? " : "") + "order by pq_type, item_id";
        List<Map<String, Object>> out = new ArrayList<>();
        try (Connection con = DatabaseConnection.getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {
            if (pqType != null && !pqType.isEmpty()) ps.setString(1, pqType);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    Map<String, Object> m = new LinkedHashMap<>();
                    m.put("id", rs.getLong("id")); m.put("pqType", rs.getString("pq_type"));
                    m.put("bossMobId", (Integer) rs.getObject("boss_mob_id")); m.put("itemId", rs.getInt("item_id"));
                    m.put("itemName", rs.getString("item_name")); m.put("quantity", rs.getInt("quantity"));
                    m.put("probability", rs.getDouble("probability")); m.put("remark", rs.getString("remark"));
                    out.add(m);
                }
            }
        } catch (SQLException e) { throw new RuntimeException("pq reward query failed", e); }
        return out;
    }

    public boolean saveReward(String pqType, Integer bossMobId, int itemId, String itemName, int quantity, double probability, String remark, String operator) {
        String sql = "insert into pq_reward_config (pq_type, boss_mob_id, item_id, item_name, quantity, probability, remark) values (?,?,?,?,?,?,?)";
        try (Connection con = DatabaseConnection.getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setString(1, pqType);
            if (bossMobId == null) ps.setNull(2, java.sql.Types.INTEGER); else ps.setInt(2, bossMobId);
            ps.setInt(3, itemId); ps.setString(4, itemName); ps.setInt(5, quantity);
            ps.setBigDecimal(6, java.math.BigDecimal.valueOf(probability)); ps.setString(7, remark);
            ps.executeUpdate();
        } catch (SQLException e) { throw new RuntimeException("pq reward save failed", e); }
        logOp(operator, "ADD_REWARD", pqType, "item=" + itemId + " x" + quantity + " " + probability + "%");
        return true;
    }

    public boolean deleteReward(long id, String operator) {
        try (Connection con = DatabaseConnection.getConnection();
             PreparedStatement ps = con.prepareStatement("delete from pq_reward_config where id=?")) {
            ps.setLong(1, id); ps.executeUpdate();
        } catch (SQLException e) { throw new RuntimeException("pq reward delete failed", e); }
        logOp(operator, "DEL_REWARD", "", "id=" + id);
        return true;
    }

    private void logOp(String operator, String opType, String pqType, String detail) {
        String sql = "insert into expedition_boss_op_log (operator, op_type, expedition_type, target_cid, detail, op_at) values (?,?,?,null,?,now())";
        try (Connection con = DatabaseConnection.getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setString(1, operator == null ? "system" : operator); ps.setString(2, "PQ_" + opType);
            ps.setString(3, pqType == null ? "" : pqType); ps.setString(4, detail);
            ps.executeUpdate();
        } catch (SQLException e) { /* 审计非关键路径 */ }
    }
}
