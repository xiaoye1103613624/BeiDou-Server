package org.gms.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.AllArgsConstructor;
import org.gms.constants.api.ApiConstant;
import org.gms.dao.entity.GameNoticeDO;
import org.gms.dao.mapper.GameNoticeMapper;
import org.gms.model.dto.ResultBody;
import org.gms.service.GameNoticeService;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/** 游戏助手公告 web 管理（2026-12-20）：列表/新增/更新/删除。 */
@RestController
@AllArgsConstructor
@RequestMapping("/gameNotice")
public class GameNoticeController {
    private final GameNoticeService gameNoticeService;
    private final GameNoticeMapper gameNoticeMapper;

    @Tag(name = "/gameNotice/" + ApiConstant.LATEST)
    @Operation(summary = "公告列表（全部，含下架，供 web 管理）")
    @GetMapping("/" + ApiConstant.LATEST + "/list")
    public ResultBody<List<GameNoticeDO>> list() {
        return ResultBody.success(gameNoticeMapper.selectAll());
    }

    @Tag(name = "/gameNotice/" + ApiConstant.LATEST)
    @Operation(summary = "客户端查询最近 N 条启用公告")
    @GetMapping("/" + ApiConstant.LATEST + "/recent")
    public ResultBody<List<GameNoticeDO>> recent(@RequestParam(defaultValue = "7") int limit) {
        return ResultBody.success(gameNoticeService.recent(limit));
    }

    @Tag(name = "/gameNotice/" + ApiConstant.LATEST)
    @Operation(summary = "新增公告")
    @PostMapping("/" + ApiConstant.LATEST + "/add")
    public ResultBody<GameNoticeDO> add(@RequestBody GameNoticeDO notice) {
        notice.setId(null);
        gameNoticeMapper.insert(notice);
        return ResultBody.success(notice);
    }

    @Tag(name = "/gameNotice/" + ApiConstant.LATEST)
    @Operation(summary = "更新公告")
    @PutMapping("/" + ApiConstant.LATEST + "/update")
    public ResultBody<Object> update(@RequestBody GameNoticeDO notice) {
        gameNoticeMapper.update(notice);
        return ResultBody.success(null);
    }

    @Tag(name = "/gameNotice/" + ApiConstant.LATEST)
    @Operation(summary = "删除公告")
    @DeleteMapping("/" + ApiConstant.LATEST + "/delete/{id}")
    public ResultBody<Object> delete(@PathVariable long id) {
        gameNoticeMapper.deleteById(id);
        return ResultBody.success(null);
    }
}
