package org.gms.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.AllArgsConstructor;
import org.gms.constants.api.ApiConstant;
import org.gms.model.dto.ResultBody;
import org.gms.model.dto.SubmitBody;
import org.gms.service.PartyQuestService;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

/** 组队副本(PQ)链路管理 REST（2026-12-08 重构：一条=一个完整副本链路）。 */
@RestController
@AllArgsConstructor
@RequestMapping("/partyQuest")
public class PartyQuestController {
    private final PartyQuestService service;

    private String operator() {
        var auth = SecurityContextHolder.getContext().getAuthentication();
        return auth == null ? "system" : auth.getName();
    }

    @Tag(name = "/partyQuest/" + ApiConstant.LATEST)
    @Operation(summary = "副本链路列表（每条含阶段地图/Boss/奖励只读提取）")
    @GetMapping("/" + ApiConstant.LATEST + "/getChains")
    public ResultBody<List<Map<String, Object>>> getChains() { return ResultBody.success(service.getChains()); }

    @Tag(name = "/partyQuest/" + ApiConstant.LATEST)
    @Operation(summary = "设置副本链路每日次数/开关")
    @PostMapping("/" + ApiConstant.LATEST + "/setConfig")
    public ResultBody<Boolean> setConfig(@RequestBody SubmitBody<Map<String, Object>> req) {
        Map<String, Object> d = req.getData();
        return ResultBody.success(req, service.setConfig(str(d.get("chainKey")), numOr(d.get("dailyLimit"), 0),
                Boolean.TRUE.equals(d.get("enabled")), operator(), str(d.get("remark"))));
    }

    @Tag(name = "/partyQuest/" + ApiConstant.LATEST)
    @Operation(summary = "副本链路进入/完成审计查询（ID精确+名称模糊）")
    @PostMapping("/" + ApiConstant.LATEST + "/getVisits")
    public ResultBody<List<Map<String, Object>>> getVisits(@RequestBody SubmitBody<Map<String, Object>> req) {
        Map<String, Object> d = req.getData();
        return ResultBody.success(req, service.queryVisits(str(d.get("chainKey")), num(d.get("cid")), str(d.get("name")),
                str(d.get("eventType")), str(d.get("from")), str(d.get("to")), numOr(d.get("offset"), 0), numOr(d.get("limit"), 50)));
    }

    @Tag(name = "/partyQuest/" + ApiConstant.LATEST)
    @Operation(summary = "运营目标PQ名录（截图清单，标注本端实现状态）")
    @GetMapping("/" + ApiConstant.LATEST + "/getTargetList")
    public ResultBody<List<Map<String, Object>>> getTargetList() { return ResultBody.success(service.getTargetList()); }

    private static String str(Object o) { return o == null ? null : String.valueOf(o); }
    private static Integer num(Object o) {
        if (o == null) return null;
        try { return ((Number) o).intValue(); } catch (Exception e) { return null; }
    }
    private static int numOr(Object o, int def) { Integer v = num(o); return v == null ? def : v; }
}
