package org.gms.server.weather;

import lombok.extern.slf4j.Slf4j;
import org.gms.dao.entity.*;
import org.gms.dao.mapper.*;
import org.gms.manager.ServerManager;
import org.gms.net.server.Server;
import org.gms.net.server.world.World;

import java.util.*;

/**
 * 天气配置管理器 — s9 版（2026-11-18），照 SetItemManager 的
 * 「volatile 快照 + synchronized reload 全量读表 → 不可变 map 原子替换 + 广播」骨架。
 *
 * <p>DB 是区域表现 / 季节权重 / map 归属 / override 的权威；枚举实测值是默认回退。
 * reload 把所有表读成不可变快照，构造一个 ConfigProvider 灌入 WeatherService——
 * WeatherService 保持纯静态工具，minuteOfDay 纯函数体不动，GM 命令签名不变。
 *
 * <p>注意：override 不改动 minuteOfDay 的函数体。时间冻结仍由 WeatherService 自己的
 * timeOverride 原子量承载（GM 命令/DB 恢复都走 setTime）；DB 只负责持久化与到期自愈判断，
 * reload 时把仍生效的 override 重新 setTime/setSky，过期的忽略。
 */
@Slf4j
public final class WeatherConfigManager implements WeatherService.ConfigProvider {
    private static volatile Map<String, RegionCfg> regions = Collections.emptyMap();
    private static volatile Map<Integer, String> mapRegions = Collections.emptyMap();
    private static volatile Map<String, int[]> seasonWeights = Collections.emptyMap();
    private static volatile ActiveOverride activeOverride = null;
    private static volatile boolean loaded = false;

    /** 单例 provider 实例，灌给 WeatherService。 */
    private static final WeatherConfigManager PROVIDER = new WeatherConfigManager();

    private WeatherConfigManager() { }

    private static WeatherRegionMapper regionMapper() {
        return ServerManager.getApplicationContext().getBean(WeatherRegionMapper.class);
    }
    private static WeatherMapRegionMapper mapRegionMapper() {
        return ServerManager.getApplicationContext().getBean(WeatherMapRegionMapper.class);
    }
    private static WeatherSeasonWeightMapper seasonMapper() {
        return ServerManager.getApplicationContext().getBean(WeatherSeasonWeightMapper.class);
    }
    private static WeatherOverrideMapper overrideMapper() {
        return ServerManager.getApplicationContext().getBean(WeatherOverrideMapper.class);
    }

    /** 启动/热更全量加载：读 DB → 构建不可变快照 → 原子替换 → 灌入 WeatherService → 广播。 */
    public static synchronized void reload() {
        Map<String, RegionCfg> newRegions = new HashMap<>();
        Map<Integer, String> newMapRegions = new HashMap<>();
        Map<String, List<int[]>> seasonRows = new HashMap<>();
        ActiveOverride newOverride = null;
        try {
            for (WeatherRegionDO row : regionMapper().selectAll()) {
                if (row.getRegionName() == null || row.getRegionName().isBlank()) continue;
                if (row.getEnabled() != null && row.getEnabled() == 0) continue; // 禁用=用枚举默认
                RegionCfg c = new RegionCfg();
                c.forcedProfile = row.getForcedProfile();
                c.tintRgb = row.getTintRgb();
                c.bias = parseBias(row.getBiasCsv());
                newRegions.put(row.getRegionName(), c);
            }
            for (WeatherMapRegionDO row : mapRegionMapper().selectAll()) {
                if (row.getMapId() == null || row.getRegionName() == null) continue;
                newMapRegions.put(row.getMapId(), row.getRegionName());
            }
            for (WeatherSeasonWeightDO row : seasonMapper().selectAll()) {
                if (row.getSeason() == null || row.getProfileId() == null) continue;
                seasonRows.computeIfAbsent(row.getSeason().toUpperCase(), k -> new ArrayList<>())
                        .add(new int[]{row.getProfileId(), row.getWeight() == null ? 0 : row.getWeight()});
            }
            Map<String, int[]> newSeasons = new HashMap<>();
            int n = WeatherProfile.values().length;
            for (Map.Entry<String, List<int[]>> e : seasonRows.entrySet()) {
                int[] row = new int[n];
                boolean any = false;
                for (int[] cell : e.getValue()) {
                    if (cell[0] >= 0 && cell[0] < n) {
                        row[cell[0]] = Math.max(0, cell[1]);
                        any = true;
                    }
                }
                if (any) newSeasons.put(e.getKey(), row);
            }

            // 仍生效的 override：enabled=1 且未过期，取到期最晚的一条
            long now = System.currentTimeMillis();
            for (WeatherOverrideDO row : overrideMapper().selectAll()) {
                if (row.getEnabled() == null || row.getEnabled() != 1) continue;
                if (row.getExpireAt() == null || row.getExpireAt() <= now) continue; // 过期自愈
                if (newOverride == null || row.getExpireAt() > newOverride.expireAt) {
                    ActiveOverride o = new ActiveOverride();
                    o.profileId = row.getProfileId();
                    o.timeMinute = row.getTimeMinute();
                    o.bareSky = row.getBareSky() != null && row.getBareSky() == 1;
                    o.expireAt = row.getExpireAt();
                    newOverride = o;
                }
            }

            regions = Collections.unmodifiableMap(newRegions);
            mapRegions = Collections.unmodifiableMap(newMapRegions);
            seasonWeights = Collections.unmodifiableMap(newSeasons);
            activeOverride = newOverride;
            loaded = true;
            log.info("[Weather] loaded {} regions / {} map overrides / {} seasons / override={}",
                    regions.size(), mapRegions.size(), seasonWeights.size(), newOverride != null);
        } catch (Exception e) {
            log.error("[Weather] reload failed", e);
        }

        // 灌入快照 + 应用仍生效的 override 到 WeatherService 的原子量（不动 minuteOfDay 函数体）
        WeatherService.setConfigProvider(PROVIDER);
        applyOverride(activeOverride);
        broadcastAll();
    }

    /** 把 DB 里的生效 override 重新施加到 WeatherService（时间冻结用其既有 setTime API）。 */
    private static void applyOverride(ActiveOverride o) {
        if (o == null) {
            WeatherService.clearSkyOverride();
            WeatherService.clearTimeOverride();
            return;
        }
        long holdMs = o.expireAt - System.currentTimeMillis();
        if (holdMs <= 0) return;
        if (o.timeMinute != null) {
            WeatherService.setTime(o.timeMinute);
            WeatherService.setBareSky(o.bareSky);
        }
        if (o.profileId != null) {
            WeatherService.setSky((byte) o.profileId.intValue(), holdMs);
        }
    }

    /** 热更后给全服在线玩家重发天气包。 */
    private static void broadcastAll() {
        Server server = Server.getInstance();
        if (server == null || server.getWorlds() == null) return;
        for (World world : server.getWorlds()) {
            if (world == null) continue;
            WeatherPackets.broadcast(world, false);
        }
    }

    public static void ensureLoaded() {
        if (!loaded) reload();
    }

    // ------------------------------------------------ ConfigProvider 实现（只读快照）

    @Override
    public String regionForMap(int mapId) {
        return mapRegions.get(mapId);
    }

    @Override
    public Integer forcedProfile(String regionName) {
        RegionCfg c = regions.get(regionName);
        return c == null ? null : c.forcedProfile;
    }

    @Override
    public Integer regionTint(String regionName) {
        RegionCfg c = regions.get(regionName);
        return c == null ? null : c.tintRgb;
    }

    @Override
    public double[] regionBias(String regionName) {
        RegionCfg c = regions.get(regionName);
        return c == null ? null : c.bias;
    }

    @Override
    public int[] seasonWeights(String seasonName) {
        return seasonWeights.get(seasonName.toUpperCase());
    }

    @Override
    public int[] activeOverride() {
        ActiveOverride o = activeOverride;
        if (o == null) return null;
        return new int[]{o.profileId == null ? -1 : o.profileId,
                         o.timeMinute == null ? -1 : o.timeMinute,
                         o.bareSky ? 1 : 0};
    }

    /** 供 controller/state 展示：override 剩余秒数。 */
    public static int overrideRemainingSecs() {
        ActiveOverride o = activeOverride;
        if (o == null) return 0;
        long left = (o.expireAt - System.currentTimeMillis()) / 1000L;
        return left <= 0 ? 0 : (int) Math.min(Integer.MAX_VALUE, left);
    }

    /** set/clear override 后由 Service 触发 reload；这里提供立即内存态更新以便 GM 救场。 */
    public static void setLiveOverride(Integer profileId, Integer timeMinute, boolean bareSky, long holdMs) {
        ActiveOverride o = new ActiveOverride();
        o.profileId = profileId;
        o.timeMinute = timeMinute;
        o.bareSky = bareSky;
        o.expireAt = System.currentTimeMillis() + holdMs;
        activeOverride = o;
        applyOverride(o);
        broadcastAll();
    }

    public static void clearLiveOverride() {
        activeOverride = null;
        applyOverride(null);
        broadcastAll();
    }

    // ------------------------------------------------ 内部不可变结构

    private static double[] parseBias(String csv) {
        if (csv == null || csv.isBlank()) return null;
        String[] parts = csv.split(",");
        double[] out = new double[parts.length];
        try {
            for (int i = 0; i < parts.length; i++) out[i] = Double.parseDouble(parts[i].trim());
        } catch (NumberFormatException e) {
            return null;
        }
        return out.length == WeatherProfile.values().length ? out : null;
    }

    private static final class RegionCfg {
        Integer forcedProfile;
        Integer tintRgb;
        double[] bias;
    }

    private static final class ActiveOverride {
        Integer profileId;
        Integer timeMinute;
        boolean bareSky;
        long expireAt;
    }
}
