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

        for (String raw : params) {
            String arg = raw.toLowerCase();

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
            chr.dropMessage(6, "!weather [day|dusk|night|dawn] [" + WeatherProfile.namesForUsage() + "] | HH:MM | auto");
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
