package org.gms.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.AllArgsConstructor;
import org.gms.constants.api.ApiConstant;
import org.gms.dao.entity.SetItemDO;
import org.gms.model.dto.ResultBody;
import org.gms.model.dto.SubmitBody;
import org.gms.service.SetItemService;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 套装配置 Web 管理 — s9 版（2026-11-18），照 xy 分支 SetItemController 的 CRUD/reload，
 * 去掉依赖 combat.stat 的 preview/wzImport/meta 接口。保存/删除后自动热更缓存。
 */
@RestController
@AllArgsConstructor
@RequestMapping("/setItem")
public class SetItemController {
    private final SetItemService setItemService;

    @Tag(name = "/setItem/" + ApiConstant.LATEST)
    @Operation(summary = "获取套装配置列表（DB 权威）")
    @GetMapping("/" + ApiConstant.LATEST + "/list")
    public ResultBody<List<SetItemDO>> list() {
        return ResultBody.success(setItemService.listAll());
    }

    @Tag(name = "/setItem/" + ApiConstant.LATEST)
    @Operation(summary = "获取单个套装配置")
    @GetMapping("/" + ApiConstant.LATEST + "/detail/{setId}")
    public ResultBody<SetItemDO> detail(@PathVariable("setId") int setId) {
        return ResultBody.success(setItemService.getBySetId(setId));
    }

    @Tag(name = "/setItem/" + ApiConstant.LATEST)
    @Operation(summary = "保存套装配置（写库后自动热更）")
    @PostMapping("/" + ApiConstant.LATEST + "/save")
    public ResultBody<Object> save(@RequestBody SubmitBody<SetItemDO> request) {
        setItemService.save(request.getData());
        return ResultBody.success(request, null);
    }

    @Tag(name = "/setItem/" + ApiConstant.LATEST)
    @Operation(summary = "删除套装配置（自动热更）")
    @DeleteMapping("/" + ApiConstant.LATEST + "/delete/{id}")
    public ResultBody<Object> delete(@PathVariable("id") Long id) {
        setItemService.delete(id);
        return ResultBody.success(null);
    }

    @Tag(name = "/setItem/" + ApiConstant.LATEST)
    @Operation(summary = "热重载套装缓存并广播在线玩家")
    @PostMapping("/" + ApiConstant.LATEST + "/reload")
    public ResultBody<Object> reload() {
        setItemService.reload();
        return ResultBody.success(null);
    }
}
