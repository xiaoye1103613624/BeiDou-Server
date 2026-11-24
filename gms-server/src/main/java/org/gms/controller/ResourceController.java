package org.gms.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.AllArgsConstructor;
import org.gms.constants.api.ApiConstant;
import org.gms.model.dto.AssetEnsureReqDTO;
import org.gms.model.dto.AssetEnsureRtnDTO;
import org.gms.model.dto.IconCacheRtnDTO;
import org.gms.model.dto.IconResolveRtnDTO;
import org.gms.model.dto.ResultBody;
import org.gms.model.dto.SubmitBody;
import org.gms.service.ResourceManageService;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * 统一资源管理：客户端路径与图片的单一管理入口。
 * <p>
 * 各业务功能（新商城同步、资源中心、掉落/NPC/抽奖展示）只通过本控制器读取或初始化资源，
 * 路径由 {@code ClientPathService} 单点维护，图片物理落盘由 {@code SharedIconFiles} 单点维护。
 * 旧的 {@code /clientPath/v1} 与 {@code /asset/v1} 端点保留兼容，逐步收敛到此处。
 */
@RestController
@AllArgsConstructor
@RequestMapping("/resource")
public class ResourceController {
    private final ResourceManageService resourceManageService;

    // ---------- 路径（单点维护） ----------

    @Tag(name = "/resource/" + ApiConstant.LATEST)
    @Operation(summary = "客户端 Data 路径信息（全局唯一来源）")
    @GetMapping("/" + ApiConstant.LATEST + "/path")
    public ResultBody<Map<String, Object>> path() {
        return ResultBody.success(resourceManageService.pathInfo());
    }

    @Tag(name = "/resource/" + ApiConstant.LATEST)
    @Operation(summary = "设置全局客户端 Data 路径（后续所有同步默认使用）")
    @PostMapping("/" + ApiConstant.LATEST + "/path")
    public ResultBody<Map<String, Object>> setPath(@RequestBody SubmitBody<String> request) {
        return ResultBody.success(resourceManageService.setClientDataPath(request.getData()));
    }

    @Tag(name = "/resource/" + ApiConstant.LATEST)
    @Operation(summary = "校验客户端 Data 路径（不写入）")
    @PostMapping("/" + ApiConstant.LATEST + "/path/validate")
    public ResultBody<Map<String, Object>> validatePath(@RequestBody SubmitBody<String> request) {
        return ResultBody.success(resourceManageService.validateClientDataPath(request.getData()));
    }

    @Tag(name = "/resource/" + ApiConstant.LATEST)
    @Operation(summary = "列出目录下的子文件夹（路径选择弹窗）")
    @PostMapping("/" + ApiConstant.LATEST + "/path/listDirectories")
    public ResultBody<List<Map<String, Object>>> listDirectories(@RequestBody SubmitBody<String> request) {
        return ResultBody.success(resourceManageService.listDirectories(request.getData()));
    }

    // ---------- 图片（单份存储，业务只读/按需补齐） ----------

    @Tag(name = "/resource/" + ApiConstant.LATEST)
    @Operation(summary = "查询图标 URL（本地优先，CDN 兜底）")
    @GetMapping("/" + ApiConstant.LATEST + "/icon/{category}/{objectId}")
    public ResultBody<IconResolveRtnDTO> resolveIcon(
            @PathVariable String category, @PathVariable int objectId) {
        return ResultBody.success(resourceManageService.resolve(category, objectId));
    }

    @Tag(name = "/resource/" + ApiConstant.LATEST)
    @Operation(summary = "初始化/补齐单张图片（资源中心统一维护）")
    @PostMapping("/" + ApiConstant.LATEST + "/icon/ensure")
    public ResultBody<IconCacheRtnDTO> ensureOne(@RequestBody SubmitBody<Map<String, Object>> request) {
        Map<String, Object> d = request.getData() == null ? Map.of() : request.getData();
        String category = d.get("category") == null ? "item" : String.valueOf(d.get("category"));
        int objectId = d.get("objectId") == null ? 0 : ((Number) d.get("objectId")).intValue();
        boolean force = Boolean.TRUE.equals(d.get("force"));
        return ResultBody.success(resourceManageService.ensureOne(category, objectId, force));
    }

    @Tag(name = "/resource/" + ApiConstant.LATEST)
    @Operation(summary = "批量初始化/补齐图片")
    @PostMapping("/" + ApiConstant.LATEST + "/ensure")
    public ResultBody<AssetEnsureRtnDTO> ensure(@RequestBody SubmitBody<AssetEnsureReqDTO> request) {
        return ResultBody.success(resourceManageService.ensure(request.getData()));
    }

    // ---------- 逻辑视图与共用关系 ----------

    @Tag(name = "/resource/" + ApiConstant.LATEST)
    @Operation(summary = "资源类型清单（canonical/client/business 三种视图）")
    @GetMapping("/" + ApiConstant.LATEST + "/categories")
    public ResultBody<List<Map<String, Object>>> categories(
            @RequestParam(value = "view", defaultValue = "canonical") String view) {
        return ResultBody.success(resourceManageService.categories(view));
    }

    @Tag(name = "/resource/" + ApiConstant.LATEST)
    @Operation(summary = "描述资源共用关系：同 id 被哪些业务/目录引用")
    @GetMapping("/" + ApiConstant.LATEST + "/describe/{category}/{objectId}")
    public ResultBody<Map<String, Object>> describe(
            @PathVariable String category, @PathVariable int objectId) {
        return ResultBody.success(resourceManageService.describe(category, objectId));
    }

    @Tag(name = "/resource/" + ApiConstant.LATEST)
    @Operation(summary = "资源中心概览（统一根、客户端路径、Providers）")
    @GetMapping("/" + ApiConstant.LATEST + "/info")
    public ResultBody<Map<String, Object>> info() {
        return ResultBody.success(resourceManageService.info());
    }
}
