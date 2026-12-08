package org.gms.service;

import lombok.AllArgsConstructor;
import org.gms.util.DatabaseConnection;
import org.springframework.stereotype.Service;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 组队副本(PQ)链路管理服务（2026-12-08 重构）。
 *
 * <p>一条链路 = 一个可管理的组队副本（对应一个 scripts/event/&lt;X&gt;PQ.js）。
 * 副本内部的多张阶段地图属于同一条链路的明细，不再拆成多个类型（纠正 V1.11.51 的错误粒度）。
 * 数据来源：链路常量由 tools/gen_pq_chain_dict.py 从 event 脚本只读提取；奖励道具由奖励NPC的 gainItem 提取，只读展示不改玩法。
 */
@Service
public class PartyQuestService {

    /** 链路信息：标识/中文名/入口地图/时限分/boss mobId串/奖励NPC/奖励道具id串/阶段地图id数组。 */
    public record ChainInfo(String key, String nameZh, int entryMap, int timeMin,
                            String bossIds, String rewardNpc, String rewardItems, int[] stageMaps) { }

    private static final List<ChainInfo> CHAINS = List.of(
        new ChainInfo("AmoriaPQ", "爱情迷宫", 670010200, 75, "9400536", "9201048", "", new int[]{670010200,670010300,670010301,670010302,670010400,670010500,670010600,670010700,670010750,670010800}),
        new ChainInfo("BossRushPQ", "Boss Rush", 970030100, 5, "", "9000037", "", new int[]{}),
        new ChainInfo("CWKPQ", "女神塔", 610030100, 2, "9400594", "9201113", "", new int[]{610030100,610030200,610030300,610030400,610030500,610030510,610030520,610030521,610030522,610030530,610030540,610030550,610030600,610030700,610030800}),
        new ChainInfo("EllinPQ", "毒雾森林", 930000000, 30, "", "2133000", "1032060,1032061,4001198", new int[]{930000000,930000100,930000200,930000300,930000400,930000500,930000600,930000700}),
        new ChainInfo("ElnathPQ", "守卫泰利斯", 921100300, 10, "", "2020008", "4031057,4031058", new int[]{}),
        new ChainInfo("GuildQuest", "家族任务", 990000000, 90, "", "9040000", "", new int[]{990000000,990000100,990000200,990000300,990000301,990000400,990000401,990000410,990000420,990000430,990000431,990000440,990000500,990000501,990000502,990000600,990000610,990000611,990000620,990000630,990000631,990000640,990000641,990000700,990000800,990000900,990001000,990001100,990001101}),
        new ChainInfo("HenesysPQ", "射手村PQ", 910010000, 10, "", "1012112", "1002798,4001158", new int[]{910010000,910010200}),
        new ChainInfo("HorntailPQ", "黑龙PQ", 240050100, 25, "", "2083001", "4001087,4001088,4001089,4001090,4001091,4001092,4001093", new int[]{240050000,240050100,240050101,240050102,240050103,240050104,240050105,240050200,240050300,240050310}),
        new ChainInfo("KerningPQ", "玩具城PQ", 103000800, 30, "", "9020000", "", new int[]{103000800,103000805}),
        new ChainInfo("LudiMazePQ", "迷路迷宫", 809050000, 15, "", "9103001", "", new int[]{}),
        new ChainInfo("LudiPQ", "废弃的塔", 922010100, 45, "", "2040034", "", new int[]{922010100,922010200,922010201,922010300,922010400,922010401,922010402,922010403,922010404,922010405,922010500,922010501,922010502,922010503,922010504,922010505,922010506,922010600,922010700,922010800,922010900,922011000,922011100}),
        new ChainInfo("OrbisPQ", "天空之城PQ", 920010000, 45, "", "2013000", "1082232,4001158", new int[]{920010000,920010100,920010200,920010300,920010400,920010500,920010600,920010601,920010602,920010603,920010604,920010700,920010800,920010900,920010910,920010911,920010912,920010920,920010921,920010922,920010930,920010931,920010932,920011000,920011100,920011200,920011300}),
        new ChainInfo("PiratePQ", "海盗船", 925100000, 4, "9300112,9300113,9300124,9300125", "2094000", "", new int[]{925100000,925100100,925100200,925100201,925100202,925100300,925100301,925100302,925100400,925100500}),
        new ChainInfo("TreasurePQ", "藏宝", 674030000, 45, "", "9220018", "", new int[]{674030000}),
        new ChainInfo("ZakumPQ", "扎昆PQ", 280010000, 30, "", "2030008", "4000082,4001017,4031061,4031062", new int[]{280010000,280010010,280010011,280010020,280010030,280010031,280010040,280010041,280010050,280010060,280010070,280010071,280010080,280010081,280010090,280010091,280010100,280010101,280010110,280010120,280010130,280010140,280010150,280011000,280011001,280011002,280011003,280011004,280011005,280011006})
    );

    public List<Map<String, Object>> getChains() {
        List<Map<String, Object>> out = new ArrayList<>();
        for (ChainInfo c : CHAINS) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("chainKey", c.key());
            m.put("nameZh", c.nameZh());
            m.put("entryMap", c.entryMap() > 0 ? c.entryMap() : null);
            m.put("stageCount", c.stageMaps().length);
            m.put("stageMaps", c.stageMaps());
            m.put("bossMobs", bossList(c));
            m.put("hasBoss", !c.bossIds().isEmpty());
            m.put("timeLimitMin", c.timeMin());
            m.put("rewardNpc", c.rewardNpc());
            m.put("rewardItems", itemList(c.rewardItems()));
            // 合并 pq_chain 表的每日次数/开关（缺配置默认0=不限、enabled=1）
            int[] cfg = configOf(c.key());
            m.put("dailyLimit", cfg[0]);
            m.put("enabled", cfg[1] == 1);
            out.add(m);
        }
        return out;
    }

    private static List<Integer> bossList(ChainInfo c) {
        List<Integer> out = new ArrayList<>();
        if (!c.bossIds().isEmpty()) for (String s : c.bossIds().split(",")) out.add(Integer.parseInt(s));
        return out;
    }
    private static List<Integer> itemList(String csv) {
        List<Integer> out = new ArrayList<>();
        if (!csv.isEmpty()) for (String s : csv.split(",")) out.add(Integer.parseInt(s));
        return out;
    }

    private int[] configOf(String chainKey) {
        int[] def = new int[]{0, 1};
        try (Connection con = DatabaseConnection.getConnection();
             PreparedStatement ps = con.prepareStatement("select daily_limit, enabled from pq_chain where chain_key=?")) {
            ps.setString(1, chainKey);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) { def[0] = rs.getInt(1); def[1] = rs.getInt(2); }
            }
        } catch (SQLException e) { /* 配置表缺失时默认 */ }
        return def;
    }

    public boolean setConfig(String chainKey, int dailyLimit, boolean enabled, String operator, String remark) {
        if (chainKey == null || dailyLimit < 0) return false;
        String sql = "insert into pq_chain (chain_key, name_zh, daily_limit, enabled, remark) values (?,?,?,?,?) "
                + "on duplicate key update daily_limit=values(daily_limit), enabled=values(enabled), remark=values(remark)";
        try (Connection con = DatabaseConnection.getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {
            String name = CHAINS.stream().filter(c -> c.key().equals(chainKey)).map(ChainInfo::nameZh).findFirst().orElse(chainKey);
            ps.setString(1, chainKey); ps.setString(2, name); ps.setInt(3, dailyLimit);
            ps.setInt(4, enabled ? 1 : 0); ps.setString(5, remark); ps.executeUpdate();
        } catch (SQLException e) { throw new RuntimeException("pq chain config save failed", e); }
        logOp(operator, "SET_CHAIN_CONFIG", chainKey, "limit=" + dailyLimit + ", enabled=" + enabled);
        return true;
    }

    /** 写链路级进入/完成审计（静态入口，供 Expedition/遗留 PQ 代码调用）。 */
    public static void logVisit(int worldId, int channelId, String chainKey, int cid, String name,
                                String eventType, long durationMs, String detail) {
        String sql = "insert into pq_visit_log (world_id, channel_id, pq_type, character_id, character_name, "
                + "event_type, duration_ms, detail, event_at) values (?,?,?,?,?,?,?,?,now())";
        try (Connection con = DatabaseConnection.getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setInt(1, worldId); ps.setInt(2, channelId); ps.setString(3, chainKey);
            ps.setInt(4, cid); ps.setString(5, name); ps.setString(6, eventType);
            ps.setLong(7, durationMs); ps.setString(8, detail == null ? "" : detail);
            ps.executeUpdate();
        } catch (SQLException e) { /* 审计非关键路径 */ }
    }

    public List<Map<String, Object>> queryVisits(String chainKey, Integer cid, String name, String eventType,
                                                  String from, String to, int offset, int limit) {
        StringBuilder where = new StringBuilder(" where 1=1 ");
        List<Object> args = new ArrayList<>();
        if (chainKey != null && !chainKey.isEmpty()) { where.append(" and pq_type=? "); args.add(chainKey); }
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
                    m.put("channelId", rs.getInt("channel_id")); m.put("chainKey", rs.getString("pq_type"));
                    m.put("characterId", rs.getInt("character_id")); m.put("characterName", rs.getString("character_name"));
                    m.put("eventType", rs.getString("event_type")); m.put("durationMs", rs.getLong("duration_ms"));
                    m.put("detail", rs.getString("detail")); m.put("eventAt", rs.getTimestamp("event_at"));
                    out.add(m);
                }
            }
        } catch (SQLException e) { throw new RuntimeException("pq visit query failed", e); }
        return out;
    }

    public List<Map<String, Object>> getTargetList() {
        String[][] targets = {
                {"70", "罗密欧与朱丽叶", "4人", "固定4人"}, {"80", "奈特的金字塔", "1~4人", "单人也能进"},
                {"110", "克里塞", "1~4人", "单人友好"}, {"120", "玩具城", "3~6人", "需凑满3人"},
                {"130", "海盗船", "3~6人", "同上"}, {"140", "逃脱", "3~6人", "同上"},
                {"150", "御龙魔", "3~6人", "同上"}, {"160", "陷入危险的坎特", "2~6人", "两人即可开"},
                {"170", "侏儒帝王的复活", "2~6人", "缺人时的折中选择"}, {"", "月妙", "", "用户补充(截图未列等级)"},
        };
        List<Map<String, Object>> out = new ArrayList<>();
        for (String[] d : targets) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("level", d[0]); m.put("name", d[1]); m.put("size", d[2]); m.put("note", d[3]);
            m.put("status", "目标名录(本端未实现或待核对)");
            out.add(m);
        }
        return out;
    }

    private void logOp(String operator, String opType, String chainKey, String detail) {
        String sql = "insert into expedition_boss_op_log (operator, op_type, expedition_type, target_cid, detail, op_at) values (?,?,?,null,?,now())";
        try (Connection con = DatabaseConnection.getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setString(1, operator == null ? "system" : operator); ps.setString(2, "PQ_" + opType);
            ps.setString(3, chainKey == null ? "" : chainKey); ps.setString(4, detail); ps.executeUpdate();
        } catch (SQLException e) { /* 审计非关键 */ }
    }
}
