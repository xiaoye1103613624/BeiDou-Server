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

/** 组队副本(PQ)完整信息管理 REST（2026-12-08）。 */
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
    @Operation(summary = "PQ类型列表（中文名/地图/每日次数/开关）")
    @GetMapping("/" + ApiConstant.LATEST + "/getTypes")
    public ResultBody<List<Map<String, Object>>> getTypes() { return ResultBody.success(service.getTypes()); }

    @Tag(name = "/partyQuest/" + ApiConstant.LATEST)
    @Operation(summary = "运营目标PQ名录（截图清单，标注本端实现状态）")
    @GetMapping("/" + ApiConstant.LATEST + "/getTargetList")
    public ResultBody<List<Map<String, Object>>> getTargetList() { return ResultBody.success(service.getTargetPqList()); }

    @Tag(name = "/partyQuest/" + ApiConstant.LATEST)
    @Operation(summary = "设置PQ每日次数/开关")
    @PostMapping("/" + ApiConstant.LATEST + "/setConfig")
    public ResultBody<Boolean> setConfig(@RequestBody SubmitBody<Map<String, Object>> req) {
        Map<String, Object> d = req.getData();
        return ResultBody.success(req, service.setConfig(str(d.get("pqType")), numOr(d.get("dailyLimit"), 0),
                Boolean.TRUE.equals(d.get("enabled")), operator(), str(d.get("remark"))));
    }

    @Tag(name = "/partyQuest/" + ApiConstant.LATEST)
    @Operation(summary = "PQ进入/完成审计查询（ID精确+名称模糊）")
    @PostMapping("/" + ApiConstant.LATEST + "/getVisits")
    public ResultBody<List<Map<String, Object>>> getVisits(@RequestBody SubmitBody<Map<String, Object>> req) {
        Map<String, Object> d = req.getData();
        return ResultBody.success(req, service.queryVisits(str(d.get("pqType")), num(d.get("cid")), str(d.get("name")),
                str(d.get("eventType")), str(d.get("from")), str(d.get("to")), numOr(d.get("offset"), 0), numOr(d.get("limit"), 50)));
    }

    @Tag(name = "/partyQuest/" + ApiConstant.LATEST)
    @Operation(summary = "PQ掉落配置查询")
    @GetMapping("/" + ApiConstant.LATEST + "/getRewards")
    public ResultBody<List<Map<String, Object>>> getRewards(@org.springframework.web.bind.annotation.RequestParam(name = "pqType", required = false) String pqType) {
        return ResultBody.success(service.queryRewards(pqType));
    }

    @Tag(name = "/partyQuest/" + ApiConstant.LATEST)
    @Operation(summary = "新增PQ掉落配置")
    @PostMapping("/" + ApiConstant.LATEST + "/saveReward")
    public ResultBody<Boolean> saveReward(@RequestBody SubmitBody<Map<String, Object>> req) {
        Map<String, Object> d = req.getData();
        return ResultBody.success(req, service.saveReward(str(d.get("pqType")), num(d.get("bossMobId")),
                numOr(d.get("itemId"), 0), str(d.get("itemName")), numOr(d.get("quantity"), 1),
                d.get("probability") == null ? 100.0 : ((Number) d.get("probability")).doubleValue(),
                str(d.get("remark")), operator()));
    }

    @Tag(name = "/partyQuest/" + ApiConstant.LATEST)
    @Operation(summary = "删除PQ掉落配置")
    @PostMapping("/" + ApiConstant.LATEST + "/deleteReward")
    public ResultBody<Boolean> deleteReward(@RequestBody SubmitBody<Map<String, Object>> req) {
        Map<String, Object> d = req.getData();
        return ResultBody.success(req, service.deleteReward(numOr(d.get("id"), 0), operator()));
    }

    private static String str(Object o) { return o == null ? null : String.valueOf(o); }
    private static Integer num(Object o) {
        if (o == null) return null;
        try { return ((Number) o).intValue(); } catch (Exception e) { return null; }
    }
    private static int numOr(Object o, int def) { Integer v = num(o); return v == null ? def : v; }
}
