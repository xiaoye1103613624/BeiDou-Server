package org.gms.service;

import com.mybatisflex.core.query.QueryWrapper;
import lombok.AllArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.gms.dao.entity.*;
import org.gms.dao.mapper.*;
import org.gms.server.weather.WeatherConfigManager;
import org.gms.server.weather.WeatherService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;

/**
 * 天气配置服务 — s9 版（2026-11-18）。四张表的 CRUD + reload；
 * state 汇总当前天空/时钟/各维度配置数量与 override 剩余时长。
 * 全部用字符串列名 QueryWrapper，避免依赖 APT 生成的 TableDef 类名。
 */
@Service
@AllArgsConstructor
@Slf4j
public class WeatherConfigService {
    private final WeatherRegionMapper regionMapper;
    private final WeatherMapRegionMapper mapRegionMapper;
    private final WeatherSeasonWeightMapper seasonMapper;
    private final WeatherOverrideMapper overrideMapper;

    // ---- region ----
    public List<WeatherRegionDO> listRegions() {
        return regionMapper.selectAll();
    }

    @Transactional(rollbackFor = Exception.class)
    public void saveRegion(WeatherRegionDO dto) {
        if (dto == null || dto.getRegionName() == null || dto.getRegionName().isBlank()) {
            throw new IllegalArgumentException("regionName required");
        }
        dto.setUpdateTime(new Date());
        if (dto.getId() == null) {
            WeatherRegionDO ex = regionMapper.selectOneByQuery(
                    QueryWrapper.create().where("region_name = ?", dto.getRegionName()));
            if (ex != null) dto.setId(ex.getId());
        }
        if (dto.getId() == null) {
            if (dto.getCreateTime() == null) dto.setCreateTime(new Date());
            regionMapper.insert(dto);
        } else {
            regionMapper.update(dto);
        }
        reload();
    }

    @Transactional(rollbackFor = Exception.class)
    public void deleteRegion(Long id) {
        if (id != null) { regionMapper.deleteById(id); reload(); }
    }

    // ---- season weight ----
    public List<WeatherSeasonWeightDO> listSeasonWeights() {
        return seasonMapper.selectAll();
    }

    @Transactional(rollbackFor = Exception.class)
    public void saveSeasonWeight(WeatherSeasonWeightDO dto) {
        if (dto == null || dto.getSeason() == null || dto.getProfileId() == null) {
            throw new IllegalArgumentException("season and profileId required");
        }
        dto.setSeason(dto.getSeason().toUpperCase());
        dto.setUpdateTime(new Date());
        if (dto.getId() == null) {
            WeatherSeasonWeightDO ex = seasonMapper.selectOneByQuery(
                    QueryWrapper.create().where("season = ? AND profile_id = ?", dto.getSeason(), dto.getProfileId()));
            if (ex != null) dto.setId(ex.getId());
        }
        if (dto.getId() == null) {
            if (dto.getCreateTime() == null) dto.setCreateTime(new Date());
            seasonMapper.insert(dto);
        } else {
            seasonMapper.update(dto);
        }
        reload();
    }

    @Transactional(rollbackFor = Exception.class)
    public void deleteSeasonWeight(Long id) {
        if (id != null) { seasonMapper.deleteById(id); reload(); }
    }

    // ---- map region ----
    public List<WeatherMapRegionDO> listMapRegions() {
        return mapRegionMapper.selectAll();
    }

    @Transactional(rollbackFor = Exception.class)
    public void saveMapRegion(WeatherMapRegionDO dto) {
        if (dto == null || dto.getMapId() == null || dto.getRegionName() == null) {
            throw new IllegalArgumentException("mapId and regionName required");
        }
        dto.setUpdateTime(new Date());
        if (dto.getId() == null) {
            WeatherMapRegionDO ex = mapRegionMapper.selectOneByQuery(
                    QueryWrapper.create().where("map_id = ?", dto.getMapId()));
            if (ex != null) dto.setId(ex.getId());
        }
        if (dto.getId() == null) {
            if (dto.getCreateTime() == null) dto.setCreateTime(new Date());
            mapRegionMapper.insert(dto);
        } else {
            mapRegionMapper.update(dto);
        }
        reload();
    }

    @Transactional(rollbackFor = Exception.class)
    public void deleteMapRegion(Long id) {
        if (id != null) { mapRegionMapper.deleteById(id); reload(); }
    }

    // ---- override ----
    public List<WeatherOverrideDO> listOverrides() {
        return overrideMapper.selectAll();
    }

    /** 设置一条全局 override（写库 → reload 施加）。 */
    @Transactional(rollbackFor = Exception.class)
    public void setOverride(Integer profileId, Integer timeMinute, boolean bareSky, long holdMs, String remark) {
        // 同一时刻只允许一条生效 override：先把旧的 enabled=1 置 0，再插新行。
        // 否则 reload 靠「到期最晚」挑选中，GM/web 连设会堆积多条 enabled=1；
        // 一旦 holdMs 可变，「最晚到期」就未必是「最新设置」，产生语义歧义。
        // 与 clearOverride 同款两参数 updateByQuery（s9 MyBatis-Flex 实测签名）。
        overrideMapper.updateByQuery(WeatherOverrideDO.builder().enabled(0).build(),
                QueryWrapper.create().where("scope = ? AND enabled = 1", "global"));
        WeatherOverrideDO row = new WeatherOverrideDO();
        row.setScope("global");
        row.setProfileId(profileId);
        row.setTimeMinute(timeMinute);
        row.setBareSky(bareSky ? 1 : 0);
        row.setExpireAt(System.currentTimeMillis() + holdMs);
        row.setEnabled(1);
        row.setRemark(remark);
        row.setCreateTime(new Date());
        row.setUpdateTime(new Date());
        overrideMapper.insert(row);
        reload();
    }

    /** 清除全部生效 override（写库置 enabled=0 → reload）。 */
    @Transactional(rollbackFor = Exception.class)
    public void clearOverride() {
        // updateByQuery 在 s9 是两参数形式：实体(带要更新的字段) + QueryWrapper(条件)
        overrideMapper.updateByQuery(WeatherOverrideDO.builder().enabled(0).build(),
                QueryWrapper.create().where("enabled = 1"));
        reload();
    }

    /** 热重载：全表重读 → 原子替换快照 → 灌入 WeatherService → 广播。 */
    public void reload() {
        WeatherConfigManager.reload();
    }

    /** 当前运行时状态，含 override 剩余时长。 */
    public Map<String, Object> state() {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("clock", WeatherService.clockString());
        m.put("timeOverridden", WeatherService.isTimeOverridden());
        m.put("season", WeatherService.currentSeason().name());
        m.put("sky", WeatherService.skyName(WeatherService.currentSky()));
        m.put("skyOverridden", WeatherService.isOverridden());
        m.put("bareSky", WeatherService.isBareSky());
        m.put("overrideRemainingSecs", WeatherConfigManager.overrideRemainingSecs());
        m.put("regions", listRegions().size());
        m.put("seasonWeights", listSeasonWeights().size());
        m.put("mapRegions", listMapRegions().size());
        m.put("overrideRecords", listOverrides().size());
        return m;
    }
}
