/*
 * DailyGiftHandler — 192 原生 28 天每日礼物私有协议（slot2）服务端权威发奖闭环。
 *
 * 线协议（严格按需求包设计，非 192 的 710/1188）：
 *   C→S 0x3721 RecvOpcode.DAILY_GIFT_ACTION：byte action(0=OPEN,1=CLAIM) + 若 CLAIM 则 byte day(1..28)
 *   S→C 0x3722 SendOpcode.DAILY_GIFT_SNAPSHOT：
 *       respType=0 配置快照：byte currentDay, int claimedMask, byte levelMin(=33),
 *                   byte questDone(0/1), int killCount(真实quest进度 0..300), byte premiumLeft(=1),
 *                   int rewardItemIds[28], int rewardCounts[28]
 *       respType=1 领奖结果：byte resultCode, byte day, int itemId, int count
 *   resultCode: 0成功 1等级不足 2杀怪不足 3已领过 4非当前日 5月限已尽
 *
 * 所有门控在服务端：等级>=33、quest 4512 完成(300杀怪)、day==claimable 且未领、月限/premium。
 * 客户端只展示快照；发奖后先发 respType=0 快照刷新，再发 respType=1 结果弹提示。
 * 状态存 DailyGiftStore（独立表 + 内存降级），不触碰 DailyCheckin* / characters。
 */
package org.gms.net.server.handlers;

import org.gms.client.Character;
import org.gms.client.Client;
import org.gms.net.PacketHandler;
import org.gms.net.packet.InPacket;
import org.gms.server.DailyGiftRewards;
import org.gms.server.DailyGiftStore;
import org.gms.util.PacketCreator;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class DailyGiftHandler implements PacketHandler {
    private static final Logger log = LoggerFactory.getLogger(DailyGiftHandler.class);

    private static final int REQ_OPEN = 0, REQ_CLAIM = 1;
    // 结果码与协议约定一致：0成功 1等级不足 2杀怪不足 3已领过 4非当前日 5月限已尽
    private static final byte RESULT_OK = 0, RESULT_LEVEL = 1, RESULT_KILL = 2;
    private static final byte RESULT_CLAIMED = 3, RESULT_NOT_CURRENT = 4, RESULT_MONTH_LIMIT = 5;

    @Override
    public void handlePacket(InPacket p, Client c) {
        final Character player = c.getPlayer();
        if (player == null) return;
        if (p.available() <= 0) return;
        final int action = p.readByte();
        if (action != REQ_OPEN && action != REQ_CLAIM) return; // 非法 action 直接丢弃

        DailyGiftStore.State st = DailyGiftStore.get().get(player.getId());
        int claimable = st.claimableNow();
        final boolean questDone = DailyGiftRewards.questDone(player);
        final int killCount = DailyGiftRewards.killCount(player);

        try {
            if (action == REQ_CLAIM) {
                // 协议要求 CLAIM 必带 day(1..28)；缺字节时按“非当前日”回执，不读越界。
                final int day = p.available() >= 1 ? p.readByte() : 0;
                byte result = validateClaim(player, st, claimable, day);
                if (result != RESULT_OK) {
                    log.info("[DailyGift] {} 领奖被拒 result={} day={} claimable={} questDone={}",
                            player.getName(), result, day, claimable, questDone);
                    c.sendPacket(PacketCreator.dailyGiftResult(result, day, 0, 0));
                    sendSnapshot(c, st, claimable, questDone, killCount);
                    return;
                }
                // 门控全过 → 服务端权威发奖（奖励表内 itemId+count+mesos）。
                if (DailyGiftRewards.grantDay(c, day)) {
                    st.applyClaim(day);
                    DailyGiftStore.get().save(player.getId(), st);
                    log.info("[DailyGift] {} 成功领取第 {} 天礼物 itemId={} count={}",
                            player.getName(), day, DailyGiftRewards.itemId(day), DailyGiftRewards.count(day));
                    // 发奖后刷新快照（claimableNow=0 → currentDay 为最后已领日），再单独下发成功结果。
                    sendSnapshot(c, st, st.claimableNow(), DailyGiftRewards.questDone(player),
                            DailyGiftRewards.killCount(player));
                    c.sendPacket(PacketCreator.dailyGiftResult(RESULT_OK, day,
                            DailyGiftRewards.itemId(day), DailyGiftRewards.count(day)));
                    return;
                }
                log.warn("[DailyGift] {} 第 {} 天发奖失败（奖励表越界？）", player.getName(), day);
            }
        } catch (Exception e) {
            log.warn("[DailyGift] action={} 处理异常", action, e);
        }

        // OPEN（或 CLAIM 发奖异常兜底）：只发配置快照。
        sendSnapshot(c, st, claimable, questDone, killCount);
    }

    /** 服务端权威门控：等级→杀怪quest→月限→24h/天号→已领位，任一不过只发结果码，绝不发奖。 */
    private byte validateClaim(Character player, DailyGiftStore.State st, int claimable, int day) {
        if (player.getLevel() < DailyGiftRewards.MIN_LEVEL) return RESULT_LEVEL;
        if (!DailyGiftRewards.questDone(player)) return RESULT_KILL;
        if (st.premiumLeft <= 0) return RESULT_MONTH_LIMIT;
        if (claimable < 1) return RESULT_CLAIMED; // 24h 冷却内视为已领过
        if (day < 1 || day > DailyGiftRewards.CYCLE_DAYS) return RESULT_NOT_CURRENT;
        if (day != claimable) return RESULT_NOT_CURRENT;
        if ((st.claimedMask & (1 << (day - 1))) != 0) return RESULT_CLAIMED;
        return RESULT_OK;
    }

    private void sendSnapshot(Client c, DailyGiftStore.State st,
                              int claimable, boolean questDone, int killCount) {
        int viewDay = claimable >= 1 ? claimable : st.day;
        c.sendPacket(PacketCreator.dailyGiftSnapshot(
                viewDay, st.claimedMask, DailyGiftRewards.MIN_LEVEL,
                questDone ? (byte) 1 : (byte) 0, killCount, st.premiumLeft));
    }

    @Override
    public boolean validateState(Client c) {
        return true;
    }
}
