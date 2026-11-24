package org.gms.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.AllArgsConstructor;
import org.gms.constants.api.ApiConstant;
import org.gms.dao.entity.WeatherElementRuleDO;
import org.gms.model.dto.ResultBody;
import org.gms.model.dto.SubmitBody;
import org.gms.service.WeatherElementService;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/** 天气×元素规则 Web 管理（2026-11-23）。 */
@RestController
@AllArgsConstructor
@RequestMapping("/weatherElement")
public class WeatherElementController {
    private final WeatherElementService weatherElementService;

    @Tag(name = "/weatherElement/" + ApiConstant.LATEST)
    @Operation(summary = "天气元素倍率规则列表")
    @GetMapping("/{v}/list")
    public ResultBody<List<WeatherElementRuleDO>> list(@PathVariable("v") String v) {
        return ResultBody.success(weatherElementService.list());
    }

    @Tag(name = "/weatherElement/" + ApiConstant.LATEST)
    @Operation(summary = "保存天气元素倍率规则（写库后热更）")
    @PostMapping("/{v}/save")
    public ResultBody<Object> save(@PathVariable("v") String v,
                                   @RequestBody SubmitBody<WeatherElementRuleDO> request) {
        return ResultBody.success(weatherElementService.save(request.getData()));
    }

    @Tag(name = "/weatherElement/" + ApiConstant.LATEST)
    @Operation(summary = "删除天气元素倍率规则（热更）")
    @DeleteMapping("/{v}/delete/{id}")
    public ResultBody<Object> delete(@PathVariable("v") String v, @PathVariable("id") Long id) {
        weatherElementService.delete(id);
        return ResultBody.success(null);
    }

    @Tag(name = "/weatherElement/" + ApiConstant.LATEST)
    @Operation(summary = "热重载天气元素规则")
    @PostMapping("/{v}/reload")
    public ResultBody<Object> reload(@PathVariable("v") String v) {
        weatherElementService.reload();
        return ResultBody.success(null);
    }
}
