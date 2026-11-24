package org.gms.service;

import org.gms.client.Character;
import org.gms.exception.BizException;
import org.gms.net.server.Server;
import org.gms.net.server.world.World;
import org.gms.server.weather.WeatherPackets;
import org.gms.server.weather.WeatherProfile;
import org.gms.server.weather.WeatherService;
import org.gms.util.I18nUtil;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Web 天气快速切换（上一代 gms-ui 体验移植到 s9，2026-11-23）。
 *
 * <p>与 {@code WeatherConfigService}（DB 持久化配置）并列：本服务复刻旧版
 * {@code !weather} 语义的即时切换——时段/天空双轴、语义快捷（day/dusk/night/
 * dawn/midnight/clock）、分别 release、auto 一键恢复，并在切换后给全服在线
 * 玩家黄字提示。所有即时状态落在 WeatherService 的原子量上，与 GM 命令等价。
 *
 * <p>注意：s9 的 {@link WeatherConfigService#reload()} 会重新施加 DB 里的
 * override（无 DB 行时清空原子量），因此本服务的即时切换是"临时"的——
 * 任何配置页保存触发 reload 后即回到 DB 权威状态。这与旧版 GM override
 * 的临时语义一致；需要持久请在「临时覆盖」页写 DB。
 */
@Service
public class WeatherAdminService {
    // 2026-11-23 快速重置：清 DB 生效 override 用（反向依赖已由
    // WeatherConfigService 内联等价指令解除，无循环）。
    private final WeatherConfigService weatherConfigService;

    public WeatherAdminService(WeatherConfigService weatherConfigService) {
        this.weatherConfigService = weatherConfigService;
    }

    /** 时段选项（value,label），语义对齐旧版 !weather。 */
    private static final List<Map<String, String>> TIME_OPTIONS = List.of(
            opt("keep", "不改时段"),
            opt("day", "正午"),
            opt("dusk", "黄昏"),
            opt("night", "黑夜"),
            opt("dawn", "黎明"),
            opt("midnight", "午夜（裸天）"),
            opt("clock", "指定时刻"),
            opt("release", "仅解除时段冻结")
    );

    private static final List<Map<String, String>> SKY_OPTIONS = buildSkyOptions();

    /** 当前运行时状态（旧版 status 契约 + s9 所需字段）。 */
    public Map<String, Object> status() {
        byte skyId = WeatherService.currentSky();
        String skyName = WeatherService.skyName(skyId);
        boolean timeFrozen = WeatherService.isTimeOverridden();
        boolean skyForced = WeatherService.isOverridden();
        boolean bareSky = WeatherService.isBareSky();

        StringBuilder cmd = new StringBuilder("!weather");
        if (!timeFrozen && !skyForced) {
            cmd.append("（当前自动）");
        } else {
            if (bareSky) {
                cmd.append(" midnight");
            } else if (timeFrozen) {
                cmd.append(' ').append(WeatherService.clockString());
            }
            if (skyForced) {
                cmd.append(' ').append(skyName);
            }
        }

        Map<String, Object> m = new LinkedHashMap<>();
        m.put("clock", WeatherService.clockString());
        m.put("wallClock", formatMinute(WeatherService.wallClockMinuteOfDay()));
        m.put("nightLevel", WeatherService.nightLevel());
        m.put("timeFrozen", timeFrozen);
        m.put("skyForced", skyForced);
        m.put("bareSky", bareSky);
        m.put("skyId", skyId);
        m.put("skyName", skyName);
        m.put("skyNameZh", skyLabelZh(skyName));
        m.put("equivalentCommand", cmd.toString().trim());
        m.put("timeOptions", TIME_OPTIONS);
        m.put("skyOptions", SKY_OPTIONS);
        return m;
    }

    /**
     * 快速切换（2026-11-23 修正）：既能"设置具体时间/天气"（写 DB override，到期自愈），
     * 也能"重置为自然"（auto/release）。
     *
     * <p>时间语义（用户拍板）：
     * - 语义时段 day/dusk/night/dawn → time_mode=1 flow：跳到该点后继续自然走（不带 FLAG_FROZEN）；
     * - 指定时刻 clock / 午夜裸天 midnight → time_mode=0 freeze：定格（原生 GM 语义）；
     * - auto / time=release / sky=release → 重置（清全部 override，时间回墙钟、天气自然 roll）。
     * 天空：任何 WeatherProfile → 写 DB，到期(by holdMs)后自愈回区域自动天气。
     *
     * <p>全部落 DB（weather_override），由 setOverride 内部 reload 施加 + 重发包；
     * 显著修复上一版"无条件重置导致设置无效"的问题。
     */
    public Map<String, Object> apply(Map<String, Object> req) {
        if (req == null) {
            throw BizException.illegalArgument("请求体为空");
        }
        boolean auto = Boolean.TRUE.equals(asBool(req.get("auto")));
        String time = normalize(req.get("time") == null ? null : req.get("time").toString());
        String sky = normalize(req.get("sky") == null ? null : req.get("sky").toString());

        // ---- 重置分支：交还自然逻辑 ----
        if (auto || (time != null && "release".equals(time) && (sky == null || "keep".equals(sky) || "release".equals(sky)))) {
            WeatherService.clearTimeOverride();
            WeatherService.clearSkyOverride();
            weatherConfigService.clearOverride();   // 含 reload：清 DB 行 + 重发包
            broadcastAll(false, true);              // 黄字提示
            return status();
        }

        Integer minute = null;
        int timeMode = 0; // 默认 freeze
        boolean bareSky = false;
        if (time != null && !"keep".equals(time)) {
            switch (time) {
                case "day", "noon" -> { minute = WeatherService.TIME_DAY; timeMode = 1; }
                case "dusk", "sunset" -> { minute = WeatherService.TIME_DUSK; timeMode = 1; }
                case "night" -> { minute = WeatherService.TIME_NIGHT; timeMode = 1; }
                case "dawn", "sunrise" -> { minute = WeatherService.TIME_DAWN; timeMode = 1; }
                case "midnight" -> { minute = WeatherService.TIME_NIGHT; timeMode = 0; bareSky = true; }
                case "clock", "freeze" -> {
                    minute = parseClock(req.get("clock") == null ? null : req.get("clock").toString());
                    if (minute == null) throw BizException.illegalArgument("时刻格式无效，请用 HH:MM");
                    timeMode = 0;
                }
                case "release" -> WeatherService.clearTimeOverride();
                default -> throw BizException.illegalArgument("未知时段: " + time);
            }
        }

        Integer profileId = null;
        if (sky != null && !"keep".equals(sky)) {
            if ("release".equals(sky)) {
                WeatherService.clearSkyOverride();
            } else {
                WeatherProfile profile = WeatherProfile.byName(sky);
                if (profile == null) profile = aliasSky(sky);
                if (profile == null) throw BizException.illegalArgument("未知天空: " + sky);
                profileId = (int) profile.id();
            }
        }

        if (minute == null && profileId == null && !bareSky) {
            throw BizException.illegalArgument("请选择时段和/或天空，或点击重置为自然");
        }

        long holdMs = WeatherService.OVERRIDE_HOLD_MS; // 到期自愈（用户：天气慢慢变化）
        weatherConfigService.setOverride(profileId, minute, timeMode, bareSky, holdMs,
                "web quick apply time=" + time + " sky=" + sky);

        boolean snap = req.get("snap") == null || Boolean.TRUE.equals(asBool(req.get("snap")));
        broadcastAll(snap, true);
        return status();
    }

    private static void broadcastAll(boolean snap, boolean notifyPlayers) {
        Server server = Server.getInstance();
        if (server == null || server.getWorlds() == null) {
            throw BizException.illegalArgument("游戏服务未在线，无法广播天气");
        }
        for (World world : server.getWorlds()) {
            if (world == null) continue;
            WeatherPackets.broadcast(world, snap);
            if (notifyPlayers) notifyWorld(world);
        }
    }

    /** 给在线玩家一条可见提示：Web 成功但画面无感时，区分「包没到」与「仅室内/白名单外」。 */
    private static void notifyWorld(World world) {
        if (world == null || world.getPlayerStorage() == null) return;
        String msg = I18nUtil.getMessage("WeatherAdmin.notify",
                WeatherService.clockString(),
                WeatherService.skyName(WeatherService.currentSky()));
        for (Character chr : world.getPlayerStorage().getAllCharacters()) {
            try {
                if (chr != null && chr.isLoggedInWorld()) chr.yellowMessage(msg);
            } catch (Exception ignored) {
                // 单人失败不阻断其余提示
            }
        }
    }

    private static List<Map<String, String>> buildSkyOptions() {
        List<Map<String, String>> list = new ArrayList<>();
        list.add(opt("keep", "不改天空"));
        for (WeatherProfile p : WeatherProfile.values()) {
            list.add(opt(p.profileName(), skyLabelZh(p.profileName())));
        }
        list.add(opt("release", "仅解除天空强制"));
        return List.copyOf(list);
    }

    private static Map<String, String> opt(String value, String label) {
        Map<String, String> o = new LinkedHashMap<>();
        o.put("value", value);
        o.put("label", label);
        return o;
    }

    private static String skyLabelZh(String name) {
        if (name == null) return "";
        return switch (name.toLowerCase(Locale.ROOT)) {
            case "clear" -> "晴朗";
            case "rain" -> "下雨";
            case "snow" -> "下雪";
            case "overcast" -> "阴天";
            case "storm" -> "暴雨";
            case "blizzard" -> "暴风雪";
            case "leaves" -> "枫叶";
            case "blossom" -> "樱花";
            case "sandstorm" -> "沙尘暴";
            default -> name;
        };
    }

    private static WeatherProfile aliasSky(String sky) {
        return switch (sky) {
            case "sunny" -> WeatherProfile.CLEAR;
            case "rainy" -> WeatherProfile.RAIN;
            case "snowy" -> WeatherProfile.SNOW;
            default -> null;
        };
    }

    private static String normalize(String s) {
        if (s == null) return null;
        String t = s.trim().toLowerCase(Locale.ROOT);
        return t.isEmpty() ? null : t;
    }

    private static Boolean asBool(Object o) {
        if (o == null) return null;
        if (o instanceof Boolean) return (Boolean) o;
        return Boolean.parseBoolean(o.toString());
    }

    private static String formatMinute(int m) {
        int mm = Math.floorMod(m, WeatherService.MINUTES_PER_DAY);
        return String.format("%02d:%02d", mm / 60, mm % 60);
    }

    /** 与 WeatherCommand.parseClock 同语义。 */
    private static Integer parseClock(String raw) {
        if (raw == null || raw.isBlank()) return null;
        String s = raw.trim();
        try {
            int h;
            int m = 0;
            int colon = s.indexOf(':');
            if (colon >= 0) {
                h = Integer.parseInt(s.substring(0, colon));
                m = Integer.parseInt(s.substring(colon + 1));
            } else if (s.length() == 4) {
                h = Integer.parseInt(s.substring(0, 2));
                m = Integer.parseInt(s.substring(2));
            } else {
                h = Integer.parseInt(s);
            }
            if (h < 0 || h > 23 || m < 0 || m > 59) return null;
            return h * 60 + m;
        } catch (NumberFormatException e) {
            return null;
        }
    }
}
