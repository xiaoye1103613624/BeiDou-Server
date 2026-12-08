package org.gms.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.AllArgsConstructor;
import org.gms.constants.api.ApiConstant;
import org.gms.model.dto.ResultBody;
import org.gms.model.dto.SubmitBody;
import org.gms.model.dto.WildBossBatchReqDTO;
import org.gms.model.dto.WildBossDefVO;
import org.gms.model.dto.WildBossKillReqDTO;
import org.gms.model.dto.WildBossMatrixVO;
import org.gms.model.dto.WildBossOpReqDTO;
import org.gms.model.dto.WildBossStateVO;
import org.gms.service.WildBossService;
import org.gms.server.wildboss.WildBossStore.KillRow;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** 野外 Boss 管理 REST（路径风格对齐 ConfigController：/{controller}/{version}/{action}）。 */
@RestController
@AllArgsConstructor
@RequestMapping("/wildBoss")
public class WildBossController {

    private final WildBossService service;

    private String operator() {
        var auth = SecurityContextHolder.getContext().getAuthentication();
        return auth == null ? "system" : auth.getName();
    }

    @Tag(name = "/wildBoss/" + ApiConstant.LATEST)
    @Operation(summary = "Boss 定义列表")
    @GetMapping("/" + ApiConstant.LATEST + "/getDefList")
    public ResultBody<List<WildBossDefVO>> getDefList() {
        return ResultBody.success(service.getDefs());
    }

    @Tag(name = "/wildBoss/" + ApiConstant.LATEST)
    @Operation(summary = "全部频道实时状态（管理端 1 分钟轮询）")
    @GetMapping("/" + ApiConstant.LATEST + "/getStateList")
    public ResultBody<List<WildBossStateVO>> getStateList() {
        return ResultBody.success(service.getStates());
    }

    @Tag(name = "/wildBoss/" + ApiConstant.LATEST)
    @Operation(summary = "矩阵视图：按大区聚合，Boss行×频道列状态（含死亡线路标记，供默认勾选）")
    @GetMapping("/" + ApiConstant.LATEST + "/getMatrix")
    public ResultBody<WildBossMatrixVO> getMatrix(@org.springframework.web.bind.annotation.RequestParam(name = "worldId", defaultValue = "0") int worldId) {
        return ResultBody.success(service.getMatrix(worldId));
    }

    @Tag(name = "/wildBoss/" + ApiConstant.LATEST)
    @Operation(summary = "批量立即刷（可指定频道/Boss，deadOnly=仅死亡线路）")
    @PostMapping("/" + ApiConstant.LATEST + "/batchSpawn")
    public ResultBody<Integer> batchSpawn(@RequestBody SubmitBody<WildBossBatchReqDTO> request) {
        return ResultBody.success(request, service.batchSpawn(request.getData(), operator()));
    }

    @Tag(name = "/wildBoss/" + ApiConstant.LATEST)
    @Operation(summary = "立即刷")
    @PostMapping("/" + ApiConstant.LATEST + "/spawnNow")
    public ResultBody<Object> spawnNow(@RequestBody SubmitBody<WildBossOpReqDTO> request) {
        return ResultBody.success(request, service.spawnNow(request.getData(), operator()));
    }

    @Tag(name = "/wildBoss/" + ApiConstant.LATEST)
    @Operation(summary = "延迟刷新")
    @PostMapping("/" + ApiConstant.LATEST + "/delay")
    public ResultBody<Object> delay(@RequestBody SubmitBody<WildBossOpReqDTO> request) {
        return ResultBody.success(request, service.delay(request.getData(), operator()));
    }

    @Tag(name = "/wildBoss/" + ApiConstant.LATEST)
    @Operation(summary = "禁用/启用")
    @PostMapping("/" + ApiConstant.LATEST + "/setEnabled")
    public ResultBody<Object> setEnabled(@RequestBody SubmitBody<WildBossOpReqDTO> request) {
        return ResultBody.success(request, service.setEnabled(request.getData(), operator()));
    }

    @Tag(name = "/wildBoss/" + ApiConstant.LATEST)
    @Operation(summary = "改间隔（秒，重启还原）")
    @PostMapping("/" + ApiConstant.LATEST + "/setInterval")
    public ResultBody<Object> setInterval(@RequestBody SubmitBody<WildBossOpReqDTO> request) {
        return ResultBody.success(request, service.setInterval(request.getData(), operator()));
    }

    @Tag(name = "/wildBoss/" + ApiConstant.LATEST)
    @Operation(summary = "击杀记录（按日期/大区/频道/Boss/击杀者/队伍/MVP 筛选，逐队员明细）")
    @PostMapping("/" + ApiConstant.LATEST + "/getKillList")
    public ResultBody<List<KillRow>> getKillList(@RequestBody SubmitBody<WildBossKillReqDTO> request) {
        return ResultBody.success(request, service.getKills(request.getData()));
    }

    @Tag(name = "/wildBoss/" + ApiConstant.LATEST)
    @Operation(summary = "管理器是否启用")
    @GetMapping("/" + ApiConstant.LATEST + "/enabled")
    public ResultBody<Boolean> enabled() {
        return ResultBody.success(service.isManagerEnabled());
    }
}
