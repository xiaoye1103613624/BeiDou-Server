package org.gms.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.AllArgsConstructor;
import org.gms.constants.api.ApiConstant;
import org.gms.dao.entity.BreakthroughTierDO;
import org.gms.dao.entity.WitchActivityConfigDO;
import org.gms.dao.entity.WitchRewardDO;
import org.gms.model.dto.ResultBody;
import org.gms.model.dto.SubmitBody;
import org.gms.service.WitchConfigService;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/** 魔女森林 / 突破石配置 Web 管理 API — CRUD + reload 热更。 */
@RestController
@AllArgsConstructor
@RequestMapping("/witchConfig")
public class WitchConfigController {
    private final WitchConfigService witchConfigService;

    @Tag(name = "/witchConfig/" + ApiConstant.LATEST)
    @Operation(summary = "奖项列表")
    @GetMapping("/" + ApiConstant.LATEST + "/reward/list")
    public ResultBody<List<WitchRewardDO>> listRewards() {
        return ResultBody.success(witchConfigService.listRewards());
    }

    @Tag(name = "/witchConfig/" + ApiConstant.LATEST)
    @Operation(summary = "保存奖项（写库后自动热更）")
    @PostMapping("/" + ApiConstant.LATEST + "/reward/save")
    public ResultBody<Object> saveReward(@RequestBody SubmitBody<WitchRewardDO> request) {
        witchConfigService.saveReward(request.getData());
        return ResultBody.success(request, null);
    }

    @Tag(name = "/witchConfig/" + ApiConstant.LATEST)
    @Operation(summary = "删除奖项")
    @DeleteMapping("/" + ApiConstant.LATEST + "/reward/delete/{id}")
    public ResultBody<Object> deleteReward(@PathVariable("id") Long id) {
        witchConfigService.deleteReward(id);
        return ResultBody.success(null);
    }

    @Tag(name = "/witchConfig/" + ApiConstant.LATEST)
    @Operation(summary = "档位列表")
    @GetMapping("/" + ApiConstant.LATEST + "/tier/list")
    public ResultBody<List<BreakthroughTierDO>> listTiers() {
        return ResultBody.success(witchConfigService.listTiers());
    }

    @Tag(name = "/witchConfig/" + ApiConstant.LATEST)
    @Operation(summary = "保存档位（写库后自动热更）")
    @PostMapping("/" + ApiConstant.LATEST + "/tier/save")
    public ResultBody<Object> saveTier(@RequestBody SubmitBody<BreakthroughTierDO> request) {
        witchConfigService.saveTier(request.getData());
        return ResultBody.success(request, null);
    }

    @Tag(name = "/witchConfig/" + ApiConstant.LATEST)
    @Operation(summary = "删除档位")
    @DeleteMapping("/" + ApiConstant.LATEST + "/tier/delete/{id}")
    public ResultBody<Object> deleteTier(@PathVariable("id") Long id) {
        witchConfigService.deleteTier(id);
        return ResultBody.success(null);
    }

    @Tag(name = "/witchConfig/" + ApiConstant.LATEST)
    @Operation(summary = "全局配置（单行，表空返回 null）")
    @GetMapping("/" + ApiConstant.LATEST + "/config/get")
    public ResultBody<WitchActivityConfigDO> getConfig() {
        return ResultBody.success(witchConfigService.getConfig());
    }

    @Tag(name = "/witchConfig/" + ApiConstant.LATEST)
    @Operation(summary = "保存全局配置（写库后自动热更）")
    @PostMapping("/" + ApiConstant.LATEST + "/config/save")
    public ResultBody<Object> saveConfig(@RequestBody SubmitBody<WitchActivityConfigDO> request) {
        witchConfigService.saveConfig(request.getData());
        return ResultBody.success(request, null);
    }

    @Tag(name = "/witchConfig/" + ApiConstant.LATEST)
    @Operation(summary = "删除全局配置（严格语义下活动将不可用）")
    @DeleteMapping("/" + ApiConstant.LATEST + "/config/delete/{id}")
    public ResultBody<Object> deleteConfig(@PathVariable("id") Long id) {
        witchConfigService.deleteConfig(id);
        return ResultBody.success(null);
    }

    @Tag(name = "/witchConfig/" + ApiConstant.LATEST)
    @Operation(summary = "热重载配置缓存（含时段过滤）+ 反馈当前生效条目数")
    @PostMapping("/" + ApiConstant.LATEST + "/reload")
    public ResultBody<Object> reload() {
        witchConfigService.reload();
        // reload 后按（可能变化的）cycle_minutes 重建定时器，让时间轮换配置即时生效。
        org.gms.server.witch.WitchRotationTask.register();
        java.util.Map<String, Object> state = new java.util.LinkedHashMap<>();
        state.put("activeRewards", org.gms.server.witch.WitchConfigManager.activeRewardCount());
        state.put("activeTiers", org.gms.server.witch.WitchConfigManager.activeTierCount());
        state.put("hasConfig", org.gms.server.witch.WitchConfigManager.hasConfig());
        state.put("cycleMinutes", org.gms.server.witch.WitchConfigManager.rotationIntervalMillis() / 60000L);
        return ResultBody.success(state);
    }
}
