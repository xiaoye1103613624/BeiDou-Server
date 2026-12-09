package org.gms.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.mybatisflex.core.query.QueryWrapper;
import lombok.AllArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.gms.client.Character;
import org.gms.dao.entity.CdkBatchDO;
import org.gms.dao.entity.CdkCodeDO;
import org.gms.dao.entity.CdkExchangeLogDO;
import org.gms.dao.mapper.CdkBatchMapper;
import org.gms.dao.mapper.CdkCodeMapper;
import org.gms.dao.mapper.CdkExchangeLogMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.util.Date;
import java.util.List;
import java.util.UUID;

/**
 * CDK 卡密系统（增强版）：
 * - 难破解：HMAC-SHA256(服务端密钥, 随机载荷) 截断 20 位大写；
 * - 兑换时限：批次级 exchange_start/exchange_end，过期无效；
 * - 兑换次数：max_exchange（默认1），超出无效；
 * - 绑定礼包：gift_bag_id 优先于 reward_json，礼包自带兑换时限与物品；
 * - 审计：SponsorAuditService（账号ID+角色ID）；赞助流水：SponsorLedgerService。
 */
@Service
@Slf4j
@AllArgsConstructor
public class CdkService {
    private final CdkBatchMapper batchMapper;
    private final CdkCodeMapper codeMapper;
    private final CdkExchangeLogMapper logMapper;
    private final SponsorService sponsorService;
    private final BattlePassService battlePassService;
    private final GiftBagService giftBagService;
    private final SponsorLedgerService ledgerService;
    private final SponsorAuditService auditService;
    private final ObjectMapper objectMapper = new ObjectMapper();

    /** 服务端 HMAC 密钥：生产应移至配置/环境变量，这里用常量保证单机可用 */
    private static final byte[] HMAC_KEY =
            "XY-CDK-SECRET-2026-DO-NOT-SHARE".getBytes(StandardCharsets.UTF_8);
    private static final SecureRandom RANDOM = new SecureRandom();

    /** 生成批次与卡密（增强参数） */
    @Transactional
    public List<CdkBatchDO> createBatch(String batchName, int rechargeAmount, String rewardJson,
                                        Long giftBagId, Date exchangeStart, Date exchangeEnd,
                                        int maxExchange, int count, String remark, String createBy) {
        // 严格包含校验：CDK 不能绑定不在自己兑换区间内的礼包
        giftBagService.validateBagWithinRange(giftBagId, exchangeStart, exchangeEnd);
        CdkBatchDO batch = CdkBatchDO.builder()
                .batchName(batchName).rechargeAmount(rechargeAmount)
                .rewardJson(rewardJson).giftBagId(giftBagId == null ? 0L : giftBagId)
                .exchangeStart(exchangeStart).exchangeEnd(exchangeEnd)
                .maxExchange(Math.max(1, maxExchange))
                .totalCount(count).usedCount(0).enabled(1)
                .remark(remark == null ? "" : remark)
                .createBy(createBy == null ? "" : createBy).createTime(new Date())
                .build();
        batchMapper.insert(batch);
        for (int i = 0; i < count; i++) {
            CdkCodeDO code = CdkCodeDO.builder()
                    .batchId(batch.getId()).code(generateCode())
                    .status(0).maxExchange(Math.max(1, maxExchange))
                    .exchangeCount(0).remark(remark == null ? "" : remark)
                    .createTime(new Date())
                    .build();
            codeMapper.insert(code);
        }
        return List.of(batch);
    }

    /** 兼容旧调用（不传增强参数） */
    @Transactional
    public List<CdkBatchDO> createBatch(String batchName, int rechargeAmount, String rewardJson,
                                        int count, String createBy) {
        return createBatch(batchName, rechargeAmount, rewardJson, 0L, null, null, 1, count, "", createBy);
    }

    /** 难破解卡密：HMAC-SHA256(密钥, UUID随机载荷) 截 20 位大写 */
    private String generateCode() {
        try {
            String payload = UUID.randomUUID().toString() + RANDOM.nextLong();
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(HMAC_KEY, "HmacSHA256"));
            byte[] sig = mac.doFinal(payload.getBytes(StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder();
            for (int i = 0; i < 10; i++) sb.append(String.format("%02X", sig[i] & 0xFF));
            return sb.toString(); // 20 位十六进制，80 bit，服务端密钥不可 predicts
        } catch (Exception e) {
            throw new IllegalStateException("卡密生成失败", e);
        }
    }

    /** 兑换：校验(时限/次数) → 写赞助 → 发奖 → 审计/流水 → 记日志 */
    @Transactional
    public String redeem(String inputCode, Character chr, String ip) {
        String codeStr = inputCode == null ? "" : inputCode.trim().toUpperCase();
        if (codeStr.isEmpty()) throw new IllegalArgumentException("兑换码不能为空");
        CdkCodeDO code = codeMapper.selectOneByQuery(
                QueryWrapper.create().where("code = ?", codeStr));
        if (code == null) {
            auditFail(chr, codeStr, 0, "码不存在", ip);
            throw new IllegalArgumentException("卡号不存在");
        }
        CdkBatchDO batch = batchMapper.selectOneById(code.getBatchId());
        if (batch == null || batch.getEnabled() == null || batch.getEnabled() != 1) {
            auditFail(chr, codeStr, 0, "批次停用", ip);
            throw new IllegalArgumentException("卡密批次已停用");
        }
        // 兑换次数校验（默认1，超出无效）
        int maxEx = code.getMaxExchange() == null ? 1 : code.getMaxExchange();
        int usedEx = code.getExchangeCount() == null ? 0 : code.getExchangeCount();
        if (usedEx >= maxEx) {
            auditFail(chr, codeStr, 0, "超出兑换次数", ip);
            throw new IllegalArgumentException("该卡兑换次数已用完");
        }
        // 兑换时限校验
        Date now = new Date();
        if (batch.getExchangeStart() != null && now.before(batch.getExchangeStart())) {
            auditFail(chr, codeStr, 0, "未到兑换时间", ip);
            throw new IllegalArgumentException("尚未到兑换时间");
        }
        if (batch.getExchangeEnd() != null && now.after(batch.getExchangeEnd())) {
            auditFail(chr, codeStr, 0, "兑换已过期", ip);
            throw new IllegalArgumentException("该卡兑换已过期");
        }

        int amount = batch.getRechargeAmount() == null ? 0 : batch.getRechargeAmount();
        String rewardDesc;
        try {
            // 1) 赞助联动
            if (amount > 0) {
                sponsorService.recharge(chr.getId(), amount);
                int total = sponsorService.getTotalSponsor(chr.getId());
                ledgerService.record(chr, amount, total, "CDK兑换", codeStr);
                try { battlePassService.onSponsorRecharge(chr.getId(), amount); }
                catch (Exception e) { log.warn("CDK战令经验联动失败: {}", e.getMessage()); }
                // s9 无 BossLog blob，改用角色每日扩展值（isDaily=true 每日清零）
                try {
                    String k = "每日赞助";
                    String oldv = chr.getAbstractPlayerInteraction().getCharacterExtendValue(k, true);
                    int cur = (oldv == null || oldv.isEmpty()) ? 0 : Integer.parseInt(oldv);
                    chr.getAbstractPlayerInteraction().saveOrUpdateCharacterExtendValue(k, String.valueOf(cur + amount), true);
                } catch (Exception e) { log.warn("CDK每日赞助扩展值写入失败: {}", e.getMessage()); }
            }

            // 2) 发放奖励：优先礼包（礼包自带时限校验），否则批次 reward_json
            Long bagId = batch.getGiftBagId();
            if (bagId != null && bagId > 0) {
                // 兜底：后台可能改过区间，兑换时再校验一次严格包含
                giftBagService.validateBagWithinRange(bagId, batch.getExchangeStart(), batch.getExchangeEnd());
                giftBagService.checkExchangeable(bagId); // 礼包过期也兑换不了
                rewardDesc = giftBagService.grantBag(bagId, chr);
            } else {
                String json = batch.getRewardJson();
                rewardDesc = (json == null || json.isEmpty()) ? "空奖励" : giftBagService.grantJson(json, chr);
            }

            // 3) 更新卡密/批次计数
            code.setExchangeCount(usedEx + 1);
            if (usedEx + 1 >= maxEx) code.setStatus(1); // 达到上限即作废
            code.setCharacterId(chr.getId());
            code.setCharacterName(chr.getName());
            code.setExchangeIp(ip == null ? "" : ip);
            code.setExchangeTime(now);
            codeMapper.update(code);

            int used = (batch.getUsedCount() == null ? 0 : batch.getUsedCount()) + 1;
            batch.setUsedCount(used);
            batchMapper.update(batch);

            writeLog(code.getId(), chr.getId(), chr.getAccountId(), amount, codeStr, 1, "");
            auditService.log(chr, "CDK_REDEEM", amount,
                    "code=" + codeStr + ";reward=" + rewardDesc, "玩家", ip, true, "");
            log.info("CDK兑换成功 code={} chr={} amount={}", codeStr, chr.getId(), amount);
            return "兑换成功：" + (amount > 0 ? ("赞助+" + amount + "；") : "") + rewardDesc;
        } catch (RuntimeException e) {
            writeLog(code.getId(), chr.getId(), chr.getAccountId(), 0, codeStr, 0, e.getMessage());
            auditService.log(chr, "CDK_REDEEM", 0, "code=" + codeStr, "玩家", ip, false, e.getMessage());
            throw e;
        }
    }

    private void auditFail(Character chr, String codeStr, int amount, String reason, String ip) {
        auditService.log(chr, "CDK_REDEEM", 0, "code=" + codeStr, "玩家", ip, false, reason);
    }

    private void writeLog(Long codeId, int chrId, int accountId, int amount, String codeStr, int result, String reason) {
        CdkExchangeLogDO lg = CdkExchangeLogDO.builder()
                .codeId(codeId).characterId(chrId).accountId(accountId)
                .rechargeAmount(amount).rewardJson(codeStr)
                .result(result).failReason(reason).exchangeTime(new Date()).build();
        logMapper.insert(lg);
    }


    /**
     * NPC 脚本入口：cm.getPlayer() 就是 Character 对象，直接完成真实兑换（发奖+写赞助+审计）。
     * 返回 CdkRedeemResult 供脚本读取 getSuccess()/getMessage()。
     */
    public CdkRedeemResult redeemForScript(String inputCode, Character chr, String ip) {
        try {
            String msg = redeem(inputCode, chr, ip);
            return new CdkRedeemResult(true, msg);
        } catch (RuntimeException e) {
            return new CdkRedeemResult(false, e.getMessage() == null ? "兑换失败" : e.getMessage());
        }
    }

    /** 删除 CDK 批次：级联删除其下卡密与兑换日志（已兑换的卡密不可删批次，防审计断链） */
    @Transactional
    public void deleteBatch(Long batchId) {
        org.gms.dao.entity.CdkBatchDO batch = batchMapper.selectOneById(batchId);
        if (batch == null) throw new IllegalArgumentException("批次不存在");
        int used = batch.getUsedCount() == null ? 0 : batch.getUsedCount();
        if (used > 0) throw new IllegalStateException("该批次已有 " + used + " 张卡被兑换，禁止删除（审计留痕）");
        codeMapper.deleteByQuery(QueryWrapper.create().where("batch_id = ?", batchId));
        batchMapper.deleteById(batchId);
    }

    public List<CdkBatchDO> listBatches() {
        return batchMapper.selectAll();
    }

    /** 查询批次下卡密（管理用） */
    public List<CdkCodeDO> listCodes(Long batchId) {
        return codeMapper.selectListByQuery(QueryWrapper.create().where("batch_id = ?", batchId));
    }
}
