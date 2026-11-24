/*
 * DailyGiftCommand — @dailygift 打开 192 原生 28 天每日礼物窗（slot2 独立协议 0x3721/0x3722）。
 * 仿 CheckinCommand，但使用 DailyGiftStore / DailyGiftRewards，不触碰签到链路。
 */
package org.gms.client.command.commands.gm0;

import org.gms.client.Character;
import org.gms.client.Client;
import org.gms.client.command.Command;
import org.gms.server.DailyGiftRewards;
import org.gms.server.DailyGiftStore;
import org.gms.util.PacketCreator;

public class DailyGiftCommand extends Command {
    {
        setDescription("Open the 28-day daily gift window (192 native).");
    }

    @Override
    public void execute(Client c, String[] params) {
        final Character player = c.getPlayer();
        if (player == null) return;
        if (player.getLevel() < DailyGiftRewards.MIN_LEVEL) {
            player.dropMessage(6, "Daily Gift unlocks at Level " + DailyGiftRewards.MIN_LEVEL + ".");
            return;
        }
        DailyGiftStore.State st = DailyGiftStore.get().get(player.getId());
        int claimable = st.claimableNow();
        int viewDay = claimable >= 1 ? claimable : st.day;
        boolean questDone = DailyGiftRewards.questDone(player);
        // 与 handler 的 OPEN 分支同构：下发的 killCount 取真实 quest 进度，客户端只读展示。
        c.sendPacket(PacketCreator.dailyGiftSnapshot(viewDay, st.claimedMask,
                DailyGiftRewards.MIN_LEVEL, questDone ? 1 : 0,
                DailyGiftRewards.killCount(player), st.premiumLeft));
        if (claimable < 1) {
            long secs = st.cooldownSeconds();
            player.dropMessage(6, "Daily Gift: next reward in " + (secs / 3600) + "h "
                    + ((secs % 3600) / 60) + "m.");
        }
    }
}
