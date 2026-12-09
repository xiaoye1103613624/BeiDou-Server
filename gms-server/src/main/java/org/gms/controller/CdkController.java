package org.gms.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.AllArgsConstructor;
import org.gms.constants.api.ApiConstant;
import org.gms.dao.entity.CdkBatchDO;
import org.gms.dao.entity.CdkCodeDO;
import org.gms.model.dto.ResultBody;
import org.gms.service.CdkService;
import org.springframework.web.bind.annotation.*;

import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;
import java.util.Map;

/**
 * CDK 管理：生成卡密（礼包/时限/次数/备注）、查看批次与卡密。
 */
@RestController
@AllArgsConstructor
@RequestMapping("/cdk")
public class CdkController {
    private final CdkService cdkService;

    private Date parseDate(Object v) {
        if (v == null || String.valueOf(v).isEmpty()) return null;
        try { return new SimpleDateFormat("yyyy-MM-dd HH:mm:ss").parse(String.valueOf(v)); }
        catch (ParseException e) { throw new IllegalArgumentException("时间格式应为 yyyy-MM-dd HH:mm:ss"); }
    }

    @Tag(name = "/cdk/" + ApiConstant.LATEST)
    @Operation(summary = "生成卡密批次")
    @PostMapping("/" + ApiConstant.LATEST + "/createBatch")
    public ResultBody<List<CdkBatchDO>> createBatch(@RequestBody Map<String, Object> body) {
        String name = String.valueOf(body.getOrDefault("batchName", "赞助卡密"));
        int amount = Integer.parseInt(String.valueOf(body.getOrDefault("rechargeAmount", 0)));
        String rewardJson = String.valueOf(body.getOrDefault("rewardJson", ""));
        Object bagId = body.get("giftBagId");
        Long giftBagId = (bagId == null || String.valueOf(bagId).isEmpty() || "0".equals(String.valueOf(bagId)))
                ? 0L : Long.valueOf(String.valueOf(bagId));
        int maxExchange = Integer.parseInt(String.valueOf(body.getOrDefault("maxExchange", 1)));
        int count = Integer.parseInt(String.valueOf(body.getOrDefault("count", 1)));
        String remark = String.valueOf(body.getOrDefault("remark", ""));
        String by = String.valueOf(body.getOrDefault("createBy", "admin"));
        return ResultBody.success(cdkService.createBatch(name, amount, rewardJson, giftBagId,
                parseDate(body.get("exchangeStart")), parseDate(body.get("exchangeEnd")),
                maxExchange, count, remark, by));
    }

    @Tag(name = "/cdk/" + ApiConstant.LATEST)
    @Operation(summary = "查看卡密批次")
    @GetMapping("/" + ApiConstant.LATEST + "/listBatches")
    public ResultBody<List<CdkBatchDO>> listBatches() { return ResultBody.success(cdkService.listBatches()); }

    @Tag(name = "/cdk/" + ApiConstant.LATEST)
    @Operation(summary = "删除卡密批次（仅未兑换批次）")
    @DeleteMapping("/" + ApiConstant.LATEST + "/deleteBatch/{id}")
    public ResultBody<Void> deleteBatch(@PathVariable Long id) {
        cdkService.deleteBatch(id);
        return ResultBody.success();
    }

    @Tag(name = "/cdk/" + ApiConstant.LATEST)
    @Operation(summary = "查看批次下卡密")
    @GetMapping("/" + ApiConstant.LATEST + "/listCodes")
    public ResultBody<List<CdkCodeDO>> listCodes(@RequestParam Long batchId) {
        return ResultBody.success(cdkService.listCodes(batchId));
    }
}
