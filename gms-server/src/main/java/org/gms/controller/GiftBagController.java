package org.gms.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.AllArgsConstructor;
import org.gms.constants.api.ApiConstant;
import org.gms.dao.entity.GiftBagDO;
import org.gms.model.dto.ResultBody;
import org.gms.service.GiftBagService;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 礼包管理：配置绑定物品、兑换时间/永久、赞助商店售价。CDK 与赞助商店共用礼包。
 */
@RestController
@AllArgsConstructor
@RequestMapping("/giftbag")
public class GiftBagController {
    private final GiftBagService giftBagService;

    @Tag(name = "/giftbag/" + ApiConstant.LATEST)
    @Operation(summary = "礼包列表")
    @GetMapping("/" + ApiConstant.LATEST + "/list")
    public ResultBody<List<GiftBagDO>> list() { return ResultBody.success(giftBagService.listBags()); }

    @Tag(name = "/giftbag/" + ApiConstant.LATEST)
    @Operation(summary = "保存礼包")
    @PostMapping("/" + ApiConstant.LATEST + "/save")
    public ResultBody<GiftBagDO> save(@RequestBody GiftBagDO bag) { return ResultBody.success(giftBagService.saveBag(bag)); }

    @Tag(name = "/giftbag/" + ApiConstant.LATEST)
    @Operation(summary = "删除礼包")
    @DeleteMapping("/" + ApiConstant.LATEST + "/delete/{id}")
    public ResultBody<Void> delete(@PathVariable Long id) { giftBagService.deleteBag(id); return ResultBody.success(); }

    @Tag(name = "/giftbag/" + ApiConstant.LATEST)
    @Operation(summary = "启用/停用")
    @PostMapping("/" + ApiConstant.LATEST + "/toggle/{id}")
    public ResultBody<Void> toggle(@PathVariable Long id) { giftBagService.toggle(id); return ResultBody.success(); }
}
