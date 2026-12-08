package org.gms.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.AllArgsConstructor;
import org.gms.constants.api.ApiConstant;
import org.gms.dao.entity.SponsorAuditDO;
import org.gms.dao.entity.SponsorLedgerDO;
import org.gms.model.dto.ResultBody;
import org.gms.service.SponsorAuditService;
import org.gms.service.SponsorLedgerService;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * 赞助列表管理：账号信息 → 账号下角色赞助 → 日/周/月/季/年统计 → CDK兑换记录（审计）。
 */
@RestController
@AllArgsConstructor
@RequestMapping("/sponsor-admin")
public class SponsorAdminController {
    private final SponsorLedgerService ledgerService;
    private final SponsorAuditService auditService;

    @Tag(name = "/sponsor-admin/" + ApiConstant.LATEST)
    @Operation(summary = "账号赞助汇总（含每角色）")
    @GetMapping("/" + ApiConstant.LATEST + "/accounts")
    public ResultBody<List<Map<String, Object>>> accounts() { return ResultBody.success(ledgerService.accountSummary()); }

    @Tag(name = "/sponsor-admin/" + ApiConstant.LATEST)
    @Operation(summary = "时段统计：period=day/week/month/quarter/year/all")
    @GetMapping("/" + ApiConstant.LATEST + "/summary")
    public ResultBody<Map<String, Object>> summary(@RequestParam int accountId,
                                                    @RequestParam(required = false) Integer characterId,
                                                    @RequestParam(defaultValue = "month") String period) {
        return ResultBody.success(ledgerService.summary(accountId, characterId, period));
    }

    @Tag(name = "/sponsor-admin/" + ApiConstant.LATEST)
    @Operation(summary = "账号流水")
    @GetMapping("/" + ApiConstant.LATEST + "/accountLedger")
    public ResultBody<List<SponsorLedgerDO>> accountLedger(@RequestParam int accountId) {
        return ResultBody.success(ledgerService.byAccount(accountId));
    }

    @Tag(name = "/sponsor-admin/" + ApiConstant.LATEST)
    @Operation(summary = "角色流水")
    @GetMapping("/" + ApiConstant.LATEST + "/characterLedger")
    public ResultBody<List<SponsorLedgerDO>> characterLedger(@RequestParam int characterId) {
        return ResultBody.success(ledgerService.byCharacter(characterId));
    }

    @Tag(name = "/sponsor-admin/" + ApiConstant.LATEST)
    @Operation(summary = "审计/CDK兑换记录（可按账号或角色查）")
    @GetMapping("/" + ApiConstant.LATEST + "/audit")
    public ResultBody<List<SponsorAuditDO>> audit(@RequestParam(required = false) Integer accountId,
                                                   @RequestParam(required = false) Integer characterId,
                                                   @RequestParam(required = false) String action) {
        return ResultBody.success(auditService.list(accountId, characterId, action));
    }
}
