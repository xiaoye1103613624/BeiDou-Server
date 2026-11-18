/*
    天气系统冻结时钟命令 — s9 port (2026-11-18)。
    注意：s9 原有 gm3 NightCommand(!night) 是地图夜间特效命令(broadcastNightEffect)，
    与天气系统无关且不能覆盖；故本命令以 WeatherNightCommand / !wnight 提供 bundle 的
    "冻结世界时钟到夜晚"能力。!weather night 同样可达此效果（保留作救场）。
    Q2(2026-11-18)：写库持久化——走 WeatherConfigService.setOverride，与 web override/set 等价。
*/
package org.gms.client.command.commands.gm3;

import org.gms.client.Character;
import org.gms.client.Client;
import org.gms.client.command.Command;
import org.gms.manager.ServerManager;
import org.gms.server.weather.WeatherService;
import org.gms.service.WeatherConfigService;

public class WeatherNightCommand extends Command {
    {
        setDescription("Freeze the world clock at night (weather system).");
    }

    @Override
    public void execute(Client c, String[] params) {
        Character chr = c.getPlayer();
        WeatherConfigService weatherConfigService = ServerManager.getApplicationContext().getBean(WeatherConfigService.class);
        // 写库持久化：只冻结时间轴(00:00)，不强制天空。写库→reload→施加→广播全链路。
        weatherConfigService.setOverride(null, WeatherService.TIME_NIGHT, false,
                WeatherService.OVERRIDE_HOLD_MS, "GM !wnight by " + chr.getName());
        chr.dropMessage(6, "World time set to night. Use !weather auto to resume it.");
    }
}
