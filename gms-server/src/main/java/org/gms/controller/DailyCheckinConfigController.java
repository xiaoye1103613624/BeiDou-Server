package org.gms.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.AllArgsConstructor;
import org.gms.constants.api.ApiConstant;
import org.gms.dao.entity.DailyCheckinRewardDO;
import org.gms.model.dto.ResultBody;
import org.gms.model.dto.SubmitBody;
import org.gms.server.daily.DailyCheckinConfigManager;
import org.gms.service.DailyCheckinConfigService;
import org.springframework.web.bind.annotation.*;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** 每日签到奖励配置 Web 管理 API — 28 天列表 / 保存 / reload 热更。 */
@RestController
@AllArgsConstructor
@RequestMapping("/dailyCheckinConfig")
public class DailyCheckinConfigController {
    private final DailyCheckinConfigService service;

    @Tag(name = "/dailyCheckinConfig/" + ApiConstant.LATEST)
    @Operation(summary = "28 天奖励列表")
    @GetMapping("/" + ApiConstant.LATEST + "/list")
    public ResultBody<List<DailyCheckinRewardDO>> list() {
        return ResultBody.success(service.list());
    }

    @Tag(name = "/dailyCheckinConfig/" + ApiConstant.LATEST)
    @Operation(summary = "保存单天（按 day upsert，写库后自动热更）")
    @PostMapping("/" + ApiConstant.LATEST + "/save")
    public ResultBody<Object> save(@RequestBody SubmitBody<DailyCheckinRewardDO> request) {
        service.save(request.getData());
        return ResultBody.success(request, null);
    }

    @Tag(name = "/dailyCheckinConfig/" + ApiConstant.LATEST)
    @Operation(summary = "批量保存整表（写库后自动热更）")
    @PostMapping("/" + ApiConstant.LATEST + "/saveBatch")
    public ResultBody<Object> saveBatch(@RequestBody SubmitBody<List<DailyCheckinRewardDO>> request) {
        service.saveBatch(request.getData());
        return ResultBody.success(request, null);
    }

    @Tag(name = "/dailyCheckinConfig/" + ApiConstant.LATEST)
    @Operation(summary = "热重载配置缓存 + 反馈当前生效条目数")
    @PostMapping("/" + ApiConstant.LATEST + "/reload")
    public ResultBody<Object> reload() {
        service.reload();
        Map<String, Object> state = new LinkedHashMap<>();
        state.put("dayCount", DailyCheckinConfigManager.dayCount());
        state.put("dbBacked", DailyCheckinConfigManager.isDbBacked());
        state.put("loaded", DailyCheckinConfigManager.isLoaded());
        return ResultBody.success(state);
    }
}
