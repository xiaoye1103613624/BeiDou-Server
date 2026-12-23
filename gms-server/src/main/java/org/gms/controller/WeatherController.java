package org.gms.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.AllArgsConstructor;
import org.gms.constants.api.ApiConstant;
import org.gms.dao.entity.*;
import org.gms.model.dto.ResultBody;
import org.gms.model.dto.SubmitBody;
import org.gms.service.WeatherConfigService;
import org.gms.service.WeatherAdminService;
import org.gms.server.weather.WeatherService;
import org.gms.server.weather.SolarTerm;
import org.gms.server.weather.WeatherElementPackets;
import org.springframework.web.bind.annotation.*;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 天气配置 Web 管理 — s9 版（2026-11-18）。
 * 照 SetItemController 的 CRUD/reload 范式；{v} 为 API 版本占位（取 ApiConstant.LATEST）。
 * 保存/清除/重载后即时热更服务端缓存并广播在线玩家。
 */
@RestController
@AllArgsConstructor
@RequestMapping("/weather")
public class WeatherController {
    private final WeatherConfigService weatherConfigService;
    private final org.gms.service.WeatherIntensityService weatherIntensityService;
    // 2026-11-23: 上一代 gms-ui 的即时切换体验（时段/天空双轴 + auto + 黄字提示）
    private final WeatherAdminService weatherAdminService;

    // ---- 2026-11-23 即时切换（语义同 !weather，上一代 web 管理体验移植）----
    @Tag(name = "/weather/" + ApiConstant.LATEST)
    @Operation(summary = "即时切换世界天气/时段（语义同 !weather；双轴/release/auto；全服黄字提示）")
    @PostMapping("/{v}/apply")
    public ResultBody<Object> apply(@PathVariable("v") String v,
                                    @RequestBody(required = false) Map<String, Object> body) {
        return ResultBody.success(weatherAdminService.apply(body));
    }

    @Tag(name = "/weather/" + ApiConstant.LATEST)
    @Operation(summary = "即时切换状态（含 wallClock/nightLevel/等价指令/选项列表）")
    @GetMapping("/{v}/quick/status")
    public ResultBody<Object> quickStatus(@PathVariable("v") String v) {
        return ResultBody.success(weatherAdminService.status());
    }

    // ---- realism: intensity (0 light / 1 medium / 2 heavy) ----
    @Tag(name = "/weather/" + ApiConstant.LATEST)
    @Operation(summary = "获取天气强度档配置")
    @GetMapping("/{v}/intensity/get")
    public ResultBody<Object> intensityGet(@PathVariable("v") String v) {
        java.util.Map<String, Object> out = new java.util.HashMap<>();
        out.put("config", weatherIntensityService.getConfig());
        out.put("version", weatherIntensityService.getVersion());
        out.put("intensities", weatherIntensityService.getIntensities());
        return ResultBody.success(out);
    }

    @Tag(name = "/weather/" + ApiConstant.LATEST)
    @Operation(summary = "保存天气强度档（0轻/1中/2强，写库后即时广播）")
    @PostMapping("/{v}/intensity/save")
    public ResultBody<Object> intensitySave(@PathVariable("v") String v,
                                            @RequestBody SubmitBody<org.gms.dao.entity.WeatherIntensityConfigDO> request) {
        return ResultBody.success(weatherIntensityService.save(request.getData()));
    }

    @Tag(name = "/weather/" + ApiConstant.LATEST)
    @Operation(summary = "恢复参考语义默认强度（停止下发 DB 配置）")
    @PostMapping("/{v}/intensity/reset")
    public ResultBody<Object> intensityReset(@PathVariable("v") String v) {
        weatherIntensityService.reset();
        return ResultBody.success(null);
    }

    // ---- region ----
    @Tag(name = "/weather/" + ApiConstant.LATEST)
    @Operation(summary = "获取天气区域配置列表（DB 权威）")
    @GetMapping("/{v}/region/list")
    public ResultBody<List<WeatherRegionDO>> regionList(@PathVariable("v") String v) {
        return ResultBody.success(weatherConfigService.listRegions());
    }

    @Tag(name = "/weather/" + ApiConstant.LATEST)
    @Operation(summary = "保存天气区域配置（写库后自动热更）")
    @PostMapping("/{v}/region/save")
    public ResultBody<Object> regionSave(@PathVariable("v") String v,
                                         @RequestBody SubmitBody<WeatherRegionDO> request) {
        weatherConfigService.saveRegion(request.getData());
        return ResultBody.success(request, null);
    }

    @Tag(name = "/weather/" + ApiConstant.LATEST)
    @Operation(summary = "删除天气区域配置（自动热更）")
    @DeleteMapping("/{v}/region/delete/{id}")
    public ResultBody<Object> regionDelete(@PathVariable("v") String v, @PathVariable("id") Long id) {
        weatherConfigService.deleteRegion(id);
        return ResultBody.success(null);
    }

    // ---- season weight ----
    @Tag(name = "/weather/" + ApiConstant.LATEST)
    @Operation(summary = "获取季节权重列表")
    @GetMapping("/{v}/seasonWeight/list")
    public ResultBody<List<WeatherSeasonWeightDO>> seasonWeightList(@PathVariable("v") String v) {
        return ResultBody.success(weatherConfigService.listSeasonWeights());
    }

    @Tag(name = "/weather/" + ApiConstant.LATEST)
    @Operation(summary = "保存季节权重（自动热更）")
    @PostMapping("/{v}/seasonWeight/save")
    public ResultBody<Object> seasonWeightSave(@PathVariable("v") String v,
                                               @RequestBody SubmitBody<WeatherSeasonWeightDO> request) {
        weatherConfigService.saveSeasonWeight(request.getData());
        return ResultBody.success(request, null);
    }

    @Tag(name = "/weather/" + ApiConstant.LATEST)
    @Operation(summary = "删除季节权重（自动热更）")
    @DeleteMapping("/{v}/seasonWeight/delete/{id}")
    public ResultBody<Object> seasonWeightDelete(@PathVariable("v") String v, @PathVariable("id") Long id) {
        weatherConfigService.deleteSeasonWeight(id);
        return ResultBody.success(null);
    }

    // ---- map region ----
    @Tag(name = "/weather/" + ApiConstant.LATEST)
    @Operation(summary = "获取地图区域归属列表")
    @GetMapping("/{v}/mapRegion/list")
    public ResultBody<List<WeatherMapRegionDO>> mapRegionList(@PathVariable("v") String v) {
        return ResultBody.success(weatherConfigService.listMapRegions());
    }

    @Tag(name = "/weather/" + ApiConstant.LATEST)
    @Operation(summary = "保存地图区域归属（自动热更）")
    @PostMapping("/{v}/mapRegion/save")
    public ResultBody<Object> mapRegionSave(@PathVariable("v") String v,
                                            @RequestBody SubmitBody<WeatherMapRegionDO> request) {
        weatherConfigService.saveMapRegion(request.getData());
        return ResultBody.success(request, null);
    }

    @Tag(name = "/weather/" + ApiConstant.LATEST)
    @Operation(summary = "删除地图区域归属（自动热更）")
    @DeleteMapping("/{v}/mapRegion/delete/{id}")
    public ResultBody<Object> mapRegionDelete(@PathVariable("v") String v, @PathVariable("id") Long id) {
        weatherConfigService.deleteMapRegion(id);
        return ResultBody.success(null);
    }

    // ---- timing ----
    @Tag(name = "/weather/" + ApiConstant.LATEST)
    @Operation(summary = "获取天气时序配置（昼夜长度/重roll间隔/广播周期；库空时返回代码默认）")
    @GetMapping("/{v}/timing")
    public ResultBody<WeatherTimingConfigDO> timingGet(@PathVariable("v") String v) {
        return ResultBody.success(weatherConfigService.getTiming());
    }

    @Tag(name = "/weather/" + ApiConstant.LATEST)
    @Operation(summary = "保存天气时序配置（校验范围后写库并自动热更；广播周期下次重启生效）")
    @PostMapping("/{v}/timing/save")
    public ResultBody<Object> timingSave(@PathVariable("v") String v,
                                          @RequestBody SubmitBody<WeatherTimingConfigDO> request) {
        weatherConfigService.saveTiming(request.getData());
        return ResultBody.success(request, null);
    }

    // ---- override ----
    @Tag(name = "/weather/" + ApiConstant.LATEST)
    @Operation(summary = "获取 override 记录列表")
    @GetMapping("/{v}/override/list")
    public ResultBody<List<WeatherOverrideDO>> overrideList(@PathVariable("v") String v) {
        return ResultBody.success(weatherConfigService.listOverrides());
    }

    /** 设置一条全局 override。参数通过 query/body 均可，body 用自由 Map 承载。 */
    @Tag(name = "/weather/" + ApiConstant.LATEST)
    @Operation(summary = "设置全局天空/时间 override（写库后自动施加）")
    @PostMapping("/{v}/override/set")
    public ResultBody<Object> overrideSet(@PathVariable("v") String v,
                                          @RequestBody(required = false) Map<String, Object> body) {
        Integer profileId = body == null ? null : asInt(body.get("profileId"));
        Integer timeMinute = body == null ? null : asInt(body.get("timeMinute"));
        boolean bareSky = body != null && Boolean.TRUE.equals(asBool(body.get("bareSky")));
        long holdMs = body == null ? 0 : asLong(body.get("holdMs"), 60L * 60L * 1000L);
        String remark = body == null ? null : (String) body.get("remark");
        weatherConfigService.setOverride(profileId, timeMinute, bareSky, holdMs, remark);
        return ResultBody.success(body);
    }

    @Tag(name = "/weather/" + ApiConstant.LATEST)
    @Operation(summary = "清除全部生效 override（自动热更）")
    @PostMapping("/{v}/override/clear")
    public ResultBody<Object> overrideClear(@PathVariable("v") String v) {
        weatherConfigService.clearOverride();
        return ResultBody.success(null);
    }

    // ---- reload / state ----
    @Tag(name = "/weather/" + ApiConstant.LATEST)
    @Operation(summary = "热重载天气缓存并广播在线玩家")
    @PostMapping("/{v}/reload")
    public ResultBody<Object> reload(@PathVariable("v") String v) {
        weatherConfigService.reload();
        return ResultBody.success(null);
    }

    @Tag(name = "/weather/" + ApiConstant.LATEST)
    @Operation(summary = "当前天气运行时状态（含 override 剩余时长）")
    @GetMapping("/{v}/state")
    public ResultBody<Map<String, Object>> state(@PathVariable("v") String v) {
        return ResultBody.success(weatherConfigService.state());
    }

    /** 2026-11-23 V2：季节/节气/时段/天体/现象强度/游戏日期 的只读总览。 */
    @Tag(name = "/weather/" + ApiConstant.LATEST)
    @Operation(summary = "天气 V2 运行时总览（季节·节气·时段·天体·现象强度）")
    @GetMapping("/{v}/v2/status")
    public ResultBody<Map<String, Object>> v2Status(@PathVariable("v") String v) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("season", WeatherService.currentSeason().name());
        SolarTerm st = SolarTerm.current();
        m.put("solarTerm", st.name());
        m.put("solarTermId", st.id());
        m.put("timeBand", WeatherService.timeBand());       // 0凌晨 1早 2中 3晚夜
        m.put("minuteOfDay", WeatherService.minuteOfDay());
        m.put("nightLevel", WeatherService.nightLevel());
        m.put("gameDate", WeatherElementPackets.gameDate(java.time.LocalDate.now()));
        m.put("seasonCold", WeatherService.seasonCold());
        m.put("sky", WeatherService.currentSky() & 0xFF);
        // 2026-12-20 P4：返回运行时现象强度（Web 管理可写并广播）。
        m.put("elements", WeatherService.elements());
        m.put("elementVersion", WeatherService.elementVersion());
        return ResultBody.success(m);
    }

    /** 2026-12-20 P4：写入 EL_* 现象强度（0..3）并广播全服 0x3742。 */
    @Tag(name = "/weather/" + ApiConstant.LATEST)
    @Operation(summary = "写入天气现象强度并广播（EL_* 0..3）")
    @PostMapping("/{v}/v2/elements/save")
    public ResultBody<Object> saveV2Elements(@PathVariable("v") String v,
                                             @RequestBody(required = false) java.util.Map<String, Object> body) {
        int[] values = new int[WeatherElementPackets.ELEMENT_COUNT];
        Object raw = body == null ? null : body.get("elements");
        if (raw instanceof java.util.List<?> list) {
            for (int i = 0; i < values.length && i < list.size(); i++) {
                Integer n = asInt(list.get(i));
                values[i] = n == null ? 0 : n;
            }
        } else if (raw instanceof int[] arr) {
            System.arraycopy(arr, 0, values, 0, Math.min(arr.length, values.length));
        }
        final int version = WeatherService.setElements(values);
        // 广播全服（与 WeatherAdminService.broadcastAll 同范式）。
        org.gms.net.server.Server server = org.gms.net.server.Server.getInstance();
        if (server != null && server.getWorlds() != null) {
            int gameDate = WeatherElementPackets.gameDate(java.time.LocalDate.now());
            for (org.gms.net.server.world.World world : server.getWorlds()) {
                WeatherElementPackets.broadcast(world, version, gameDate, values);
            }
        }
        java.util.Map<String, Object> out = new LinkedHashMap<>();
        out.put("version", version);
        out.put("elements", WeatherService.elements());
        return ResultBody.success(out);
    }

    // ---- 类型转换小工具（freestyle body 容错）----
    private static Integer asInt(Object o) {
        if (o == null) return null;
        if (o instanceof Number) return ((Number) o).intValue();
        try { return Integer.parseInt(o.toString()); } catch (Exception e) { return null; }
    }
    private static Boolean asBool(Object o) {
        if (o == null) return null;
        if (o instanceof Boolean) return (Boolean) o;
        return Boolean.parseBoolean(o.toString());
    }
    private static long asLong(Object o, long def) {
        if (o == null) return def;
        if (o instanceof Number) return ((Number) o).longValue();
        try { return Long.parseLong(o.toString()); } catch (Exception e) { return def; }
    }
}
