/*
    s9 port (2026-11-18): package org.gms.*。
    Q2(2026-11-18)：GM 操作写库持久化——!weather 设置/清除 override 统一走
    WeatherConfigService.setOverride/clearOverride（写库→reload→施加→广播），
    与 web /weather/{v}/override/set|clear 完全等价，不再只改内存态。
*/
package org.gms.client.command.commands.gm2;

import org.gms.client.Character;
import org.gms.client.Client;
import org.gms.client.command.Command;
import org.gms.manager.ServerManager;
import org.gms.server.weather.WeatherProfile;
import org.gms.server.weather.WeatherService;
import org.gms.service.WeatherConfigService;

/**
 * {@code !weather} - inspect and force the world time and weather.
 *
 * <pre>
 *   !weather                     what time it is and what the sky is doing
 *   !weather day|dusk|night|dawn force the TIME (freezes the clock)
 *   !weather clear|rain|snow|... force the WEATHER (any WeatherProfile name)
 *   !weather night rain          both, in either order
 *   !weather 21:30               freeze the clock at an exact time
 *   !weather auto                release both and hand the world back
 * </pre>
 * Time and weather are two independent axes; both are world-wide and self-heal after
 * {@link WeatherService#OVERRIDE_HOLD_MS}.
 */
public class WeatherCommand extends Command {
    {
        setDescription("Show or force the world time and weather.");
    }

    @Override
    public void execute(Client c, String[] params) {
        Character chr = c.getPlayer();
        WeatherConfigService weatherConfigService = ServerManager.getApplicationContext().getBean(WeatherConfigService.class);

        if (params.length == 0) {
            report(chr);
            return;
        }

        Byte sky = null;
        Integer time = null;
        boolean bareSky = false;
        Integer setIntensity = null;   // !weather intensity 0|1|2：设置当前天空强度档

        // 索引循环：intensity 分支要消费紧随其后的值参数，for-each 无法安全跳过。
        for (int idx = 0; idx < params.length; idx++) {
            String raw = params[idx];
            String arg = raw.toLowerCase();

            // 现实化强度：设置当前天空的档（0轻/1中/2强），写库并即时广播，与 web 保存等价。
            if ("intensity".equals(arg)) {
                if (idx + 1 >= params.length) {
                    chr.dropMessage(5, "Usage: !weather intensity <0 light|1 medium|2 heavy>");
                    return;
                }
                try {
                    setIntensity = Integer.valueOf(params[++idx]);
                } catch (NumberFormatException e) {
                    chr.dropMessage(5, "Intensity must be 0, 1 or 2.");
                    return;
                }
                if (setIntensity < 0 || setIntensity > 2) {
                    chr.dropMessage(5, "Intensity must be 0, 1 or 2.");
                    return;
                }
                continue;
            }

            WeatherProfile p = WeatherProfile.byName(arg);
            if (p != null) {
                sky = p.id();
                continue;
            }

            switch (arg) {
                case "sunny": sky = WeatherProfile.CLEAR.id(); continue;
                case "rainy": sky = WeatherProfile.RAIN.id(); continue;
                case "snowy": sky = WeatherProfile.SNOW.id(); continue;
                case "day":
                case "noon": time = WeatherService.TIME_DAY; continue;
                case "night": time = WeatherService.TIME_NIGHT; continue;
                case "midnight":
                    time = WeatherService.TIME_NIGHT;
                    bareSky = true;
                    continue;
                case "dawn":
                case "sunrise": time = WeatherService.TIME_DAWN; continue;
                case "dusk":
                case "sunset": time = WeatherService.TIME_DUSK; continue;
                case "auto":
                    // Q2：写库清除全部生效 override（置 enabled=0）→ reload → 回退 WeatherService → 广播。
                    // 与 web /weather/{v}/override/clear 等价，持久生效，下次启动不会复活。
                    weatherConfigService.clearOverride();
                    chr.dropMessage(6, "Time and weather handed back to the world.");
                    return;
                default: break;
            }

            Integer parsed = parseClock(arg);
            if (parsed == null) {
                chr.dropMessage(5, "Unknown option '" + raw + "'.");
                chr.dropMessage(5, "Usage: !weather [day|dusk|night|midnight|dawn] [" + WeatherProfile.namesForUsage() + "] | HH:MM | auto");
                return;
            }
            time = parsed;
        }

        // 现实化强度：只带 intensity 参数时改当前天空的档并广播（不写 override）。
        if (setIntensity != null) {
            org.gms.service.WeatherIntensityService svc =
                    ServerManager.getApplicationContext().getBean(org.gms.service.WeatherIntensityService.class);
            int profile = sky != null ? sky.intValue() : WeatherService.currentSky();
            org.gms.dao.entity.WeatherIntensityConfigDO row = svc.getConfig();
            if (row == null) row = new org.gms.dao.entity.WeatherIntensityConfigDO();
            switch (profile) {
                case 0 -> row.setClearIntensity(setIntensity);
                case 1 -> row.setRainIntensity(setIntensity);
                case 2 -> row.setSnowIntensity(setIntensity);
                case 3 -> row.setOvercastIntensity(setIntensity);
                case 4 -> row.setStormIntensity(setIntensity);
                case 5 -> row.setBlizzardIntensity(setIntensity);
                case 6 -> row.setLeavesIntensity(setIntensity);
                case 7 -> row.setBlossomIntensity(setIntensity);
                case 8 -> row.setSandstormIntensity(setIntensity);
                default -> { chr.dropMessage(5, "Unknown sky for intensity."); return; }
            }
            row.setRemark("GM !weather intensity by " + chr.getName());
            svc.save(row);
            chr.dropMessage(6, "Sky " + WeatherService.skyName((byte) profile)
                    + " intensity set to " + setIntensity + " (" +
                    (setIntensity == 0 ? "light" : setIntensity == 1 ? "medium" : "heavy") + ").");
            return;
        }

        // Q2：写库持久化 override（profileId/timeMinute 可为 null，表示只强制其中一个轴）。
        // setOverride 内部：insert weather_override → reload → applyOverride(setTime/setSky)
        // → 广播全服。与 web /weather/{v}/override/set 完全等价，重启后仍生效直到到期自愈。
        weatherConfigService.setOverride(
                sky == null ? null : sky.intValue(),
                time,
                bareSky,
                WeatherService.OVERRIDE_HOLD_MS,
                "GM !weather by " + chr.getName());
        report(chr);
    }

    private static void report(Character chr) {
        String clock = WeatherService.clockString();
        boolean frozen = WeatherService.isTimeOverridden();
        chr.dropMessage(6, "Time " + clock + (frozen ? " (FROZEN)" : " (running)")
                + ", night level " + String.format("%.2f", WeatherService.nightLevel()));
        chr.dropMessage(6, "Sky: " + WeatherService.skyName(WeatherService.currentSky())
                + (WeatherService.isOverridden() ? " (forced)" : " (automatic)"));
        if (frozen || WeatherService.isOverridden()) {
            chr.dropMessage(6, "!weather auto to hand it back.");
        } else {
            chr.dropMessage(6, "!weather [day|dusk|night|dawn] [" + WeatherProfile.namesForUsage() + "] | HH:MM | auto | intensity <0|1|2>");
        }
    }

    private static Integer parseClock(String s) {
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
