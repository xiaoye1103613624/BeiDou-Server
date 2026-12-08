package org.gms.service;

import lombok.AllArgsConstructor;
import org.gms.config.GameConfig;
import org.gms.model.dto.WildBossOpReqDTO;
import org.gms.server.expeditions.ExpeditionBossLog;
import org.gms.server.expeditions.ExpeditionBossQueryStore;
import org.gms.server.expeditions.ExpeditionEventStore;
import org.gms.server.expeditions.ExpeditionType;
import org.gms.util.DatabaseConnection;
import org.gms.util.I18nUtil;
import org.springframework.stereotype.Service;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** 远征 Boss 管理服务：类型配置 / 次数重置 / 查询转发。 */
@Service
@AllArgsConstructor
public class ExpeditionBossService {

    private static final DateTimeFormatter DTF = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
    private final ConfigService configService;

    /** 远征类型中文名（2026-12-08：枚举名→中文，供管理端中英对照显示）。 */
    private static final Map<String, String> TYPE_NAMES = Map.ofEntries(
            Map.entry("BALROG_EASY", "炎魔(简单)"), Map.entry("BALROG_NORMAL", "炎魔(普通)"),
            Map.entry("SCARGA", "巨大蝙蝠怪"), Map.entry("SHOWA", "昭和村"),
            Map.entry("ZAKUM", "扎昆"), Map.entry("HORNTAIL", "暗黑龙王"),
            Map.entry("CHAOS_ZAKUM", "混沌扎昆"), Map.entry("CHAOS_HORNTAIL", "混沌暗黑龙王"),
            Map.entry("ARIANT", "阿里安特"), Map.entry("ARIANT1", "阿里安特1"), Map.entry("ARIANT2", "阿里安特2"),
            Map.entry("PINKBEAN", "品克缤"), Map.entry("CWKPQ", "女神塔"), Map.entry("PAPULATUS", "帕普拉图斯")
    );

    public static String typeName(String type) {
        return type == null ? "" : TYPE_NAMES.getOrDefault(type, type);
    }

    /** 13 种远征类型 + 每日次数配置。 */
    public List<Map<String, Object>> getTypes() {
        List<Map<String, Object>> out = new ArrayList<>();
        for (ExpeditionType t : ExpeditionType.values()) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("type", t.name());
            m.put("nameZh", typeName(t.name()));
            m.put("minSize", t.getMinSize());
            m.put("maxSize", t.getMaxSize());
            m.put("minLevel", t.getMinLevel());
            m.put("maxLevel", t.getMaxLevel());
            m.put("registrationMinutes", t.getRegistrationMinutes());
            int limit = 0;
            try {
                ExpeditionBossLog.BossLogEntry e = ExpeditionBossLog.BossLogEntry.valueOf(t.name());
                limit = e.entries();
            } catch (Exception ignored) { }
            m.put("dailyLimit", limit);
            out.add(m);
        }
        return out;
    }

    /** 设置每日次数（写 game_config，热更；0=不限）。 */
    public boolean setDailyLimit(String type, int limit, String operator) {
        if (type == null || limit < 0) return false;
        int old = GameConfig.getServerInt("expedition.daily_limit." + type.toLowerCase(java.util.Locale.ROOT));
        // GameConfig 读取时 key.toLowerCase，写入 code 必须全小写（历史 key 均小写，大写会读不到）
        String code = "expedition.daily_limit." + type.toLowerCase(java.util.Locale.ROOT);
        // 走 ConfigService 统一写库 + 内存热重载（addConfig/updateConfig 二者择一）
        org.gms.dao.entity.GameConfigDO cfg = configService.loadGameConfigs().stream()
                .filter(c -> "server".equals(c.getConfigType()) && code.equals(c.getConfigCode()))
                .findFirst().orElse(null);
        org.gms.dao.entity.GameConfigDO target = cfg == null
                ? org.gms.dao.entity.GameConfigDO.builder()
                    .configType("server").configSubType("Game Mechanics").configCode(code)
                    .configClazz("java.lang.Integer").configDesc("远征每日次数 " + type)
                    .configValue(String.valueOf(limit)).build()
                : org.gms.dao.entity.GameConfigDO.builder().id(cfg.getId())
                    .configValue(String.valueOf(limit)).configDesc("远征每日次数 " + type).build();
        if (cfg == null) configService.addConfig(target); else configService.updateConfig(target);
        ExpeditionEventStore.logOp(operator, "SET_LIMIT", type, null, old + "->" + limit);
        return true;
    }

    /** GM 重置/增加玩家次数：删除当日(或本周)对应记录；delta>0 表示额外增加可进入次数（记负向补偿较复杂，本版仅支持清零）。 */
    public int resetUsage(int cid, String type, boolean weekly, String operator) {
        String table = weekly ? "bosslog_weekly" : "bosslog_daily";
        String sql = "delete from " + table + " where characterid=? and bosstype=?";
        int n = 0;
        try (Connection con = DatabaseConnection.getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setInt(1, cid);
            ps.setString(2, type);
            n = ps.executeUpdate();
        } catch (SQLException e) {
            throw new RuntimeException("expedition reset usage failed", e);
        }
        ExpeditionEventStore.logOp(operator, "RESET_USAGE", type, cid, "deleted=" + n + (weekly ? " weekly" : " daily"));
        return n;
    }

    public List<ExpeditionBossQueryStore.UsageRow> queryUsage(Integer worldId, String bossType, Integer cid,
                                                              String name, Boolean weekly, int offset, int limit) {
        return ExpeditionBossQueryStore.queryUsage(worldId, bossType, cid, name, weekly, offset, limit);
    }

    public List<ExpeditionBossQueryStore.KillRow> queryKills(Integer worldId, Integer channelId, String expeditionType,
                                                             String bossName, Integer leaderCid, String leaderName,
                                                             Integer killerCid, String killerName, Integer mvpCid,
                                                             String from, String to, int offset, int limit) {
        return ExpeditionBossQueryStore.queryKills(worldId, channelId, expeditionType, bossName, leaderCid, leaderName,
                killerCid, killerName, mvpCid, parse(from), parse(to), offset, limit);
    }

    public List<ExpeditionBossQueryStore.EventRow> queryEvents(String expeditionType, Integer characterId,
                                                               String characterName, String eventType,
                                                               String from, String to, int offset, int limit) {
        return ExpeditionBossQueryStore.queryEvents(expeditionType, characterId, characterName, eventType,
                parse(from), parse(to), offset, limit);
    }

    public List<ExpeditionBossQueryStore.OpRow> queryOps(String operator, String expeditionType,
                                                         String from, String to, int offset, int limit) {
        return ExpeditionBossQueryStore.queryOps(operator, expeditionType, parse(from), parse(to), offset, limit);
    }

    public List<ExpeditionBossQueryStore.StatRow> queryStats(String groupBy, String from, String to) {
        return ExpeditionBossQueryStore.queryStats(groupBy, parse(from), parse(to));
    }

    private static Timestamp parse(String s) {
        if (s == null || s.isEmpty()) return null;
        try { return Timestamp.valueOf(LocalDateTime.parse(s, DTF)); } catch (Exception e) { return null; }
    }
}
