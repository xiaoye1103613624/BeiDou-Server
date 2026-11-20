package org.gms.service;

import com.mybatisflex.core.query.QueryWrapper;
import lombok.extern.slf4j.Slf4j;
import org.gms.client.Character;
import org.gms.dao.entity.WeatherIntensityConfigDO;
import org.gms.dao.mapper.WeatherIntensityConfigMapper;
import org.gms.net.server.Server;
import org.gms.server.weather.WeatherIntensityPackets;
import org.springframework.stereotype.Service;
import jakarta.annotation.PostConstruct;

import java.util.Arrays;

/**
 * 天气强度档配置：0=轻 / 1=中 / 2=强，9 个天空各一档。
 *
 * <p>默认值按参考 sky 语义（rain=中、storm/blizzard/sandstorm=强），
 * DB 行 enabled=0 或不存在时全部下发"参考语义默认"，保证不配时观感与插件一致。
 *
 * <p>变更即广播 0x3741；进图/登录时由 handler 侧补发一包。
 */
@Service
@Slf4j
public class WeatherIntensityService {
    /** 参考语义默认档：clear/rain/snow/overcast/leaves/blossom=中，storm/blizzard/sandstorm=强。 */
    private static final int[] DEFAULT_INTENSITIES = {1, 1, 1, 1, 2, 2, 1, 1, 2};

    private final WeatherIntensityConfigMapper intensityMapper;

    // 运行时状态字段绝不能参与 Spring 构造注入：
    // @AllArgsConstructor 曾把 int[]/int 也当作构造参数，导致
    // "No qualifying bean of type 'int'" 启动失败（2026-11-20 11:28 实测）。
    // 故去掉 Lombok 注解，手写构造器只注入 mapper。
    private volatile int[] intensities = DEFAULT_INTENSITIES.clone();
    private volatile int version = 0;

    public WeatherIntensityService(WeatherIntensityConfigMapper intensityMapper) {
        this.intensityMapper = intensityMapper;
    }

    @PostConstruct
    public void init() {
        try {
            reload();
        } catch (Exception e) {
            // DB 未就绪/表不存在时静默用默认，不阻断启动
            log.warn("[WeatherIntensity] init skipped: {}", e.getMessage());
        }
    }

    public int[] getIntensities() {
        return intensities.clone();
    }

    public int getVersion() {
        return version;
    }

    /** 按 profile id 取档，越界回中。 */
    public int intensityOf(int profileId) {
        return profileId >= 0 && profileId < intensities.length ? intensities[profileId] : 1;
    }

    public WeatherIntensityConfigDO getConfig() {
        return intensityMapper.selectOneByQuery(QueryWrapper.create().limit(1));
    }

    /** 保存强度档（0..2 校验），写库后即时生效并广播。 */
    public WeatherIntensityConfigDO save(WeatherIntensityConfigDO dto) {
        require(dto.getClearIntensity());
        require(dto.getRainIntensity());
        require(dto.getSnowIntensity());
        require(dto.getOvercastIntensity());
        require(dto.getStormIntensity());
        require(dto.getBlizzardIntensity());
        require(dto.getLeavesIntensity());
        require(dto.getBlossomIntensity());
        require(dto.getSandstormIntensity());

        WeatherIntensityConfigDO row = dto.getId() == null ? getConfig() : intensityMapper.selectOneById(dto.getId());
        if (row == null) {
            row = new WeatherIntensityConfigDO();
        }
        row.setClearIntensity(dto.getClearIntensity());
        row.setRainIntensity(dto.getRainIntensity());
        row.setSnowIntensity(dto.getSnowIntensity());
        row.setOvercastIntensity(dto.getOvercastIntensity());
        row.setStormIntensity(dto.getStormIntensity());
        row.setBlizzardIntensity(dto.getBlizzardIntensity());
        row.setLeavesIntensity(dto.getLeavesIntensity());
        row.setBlossomIntensity(dto.getBlossomIntensity());
        row.setSandstormIntensity(dto.getSandstormIntensity());
        row.setEnabled(1);
        row.setRemark(dto.getRemark());
        if (row.getId() == null) {
            intensityMapper.insert(row);
        } else {
            intensityMapper.update(row);
        }

        apply(row);
        broadcast();
        log.info("[WeatherIntensity] saved v={} intensities={}", version, Arrays.toString(intensities));
        return row;
    }

    /** 恢复代码默认（禁用 DB 行），并广播。 */
    public void reset() {
        WeatherIntensityConfigDO row = getConfig();
        if (row != null) {
            row.setEnabled(0);
            intensityMapper.update(row);
        }
        intensities = DEFAULT_INTENSITIES.clone();
        version++;
        broadcast();
        log.info("[WeatherIntensity] reset v={} defaults={}", version, Arrays.toString(intensities));
    }

    /** 启动时/热更时从 DB 装载。 */
    public void reload() {
        WeatherIntensityConfigDO row = getConfig();
        if (row != null && Integer.valueOf(1).equals(row.getEnabled())) {
            apply(row);
        } else {
            intensities = DEFAULT_INTENSITIES.clone();
            version++;
        }
        log.info("[WeatherIntensity] reload v={} intensities={}", version, Arrays.toString(intensities));
    }

    private void apply(WeatherIntensityConfigDO row) {
        intensities = new int[]{
                row.intensityOf(0), row.intensityOf(1), row.intensityOf(2), row.intensityOf(3),
                row.intensityOf(4), row.intensityOf(5), row.intensityOf(6), row.intensityOf(7),
                row.intensityOf(8)
        };
        version++;
    }

    private static void require(Integer v) {
        if (v == null || v < 0 || v > 2) {
            throw new IllegalArgumentException("intensity must be 0..2, got " + v);
        }
    }

    private void broadcast() {
        Server server = Server.getInstance();
        if (server == null || server.getWorlds() == null) {
            return;
        }
        for (var world : server.getWorlds()) {
            if (world != null) {
                WeatherIntensityPackets.broadcast(world, version, intensities);
            }
        }
    }

    /** 玩家进图/登录补发（实例方法）。 */
    public void sendTo(Character chr) {
        WeatherIntensityPackets.sendTo(chr, version, intensities);
    }

    /** 静态入口：给非 Spring 管理类（如 MapleMap）在进图时补发强度包。 */
    public static void sendToStatic(Character chr) {
        try {
            org.gms.manager.ServerManager.getApplicationContext()
                    .getBean(WeatherIntensityService.class).sendTo(chr);
        } catch (Exception ignored) {
            // 上下文未就绪时不阻断进图
        }
    }
}
