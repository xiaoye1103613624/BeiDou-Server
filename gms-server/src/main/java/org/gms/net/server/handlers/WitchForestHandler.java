/*
 * WitchForestHandler — 魔女森林抽奖（2026-11-24 完善：倒计时/奖池预览/全服广播）。
 * Wire: C->S 0x3719 [byte action: 0=OPEN,1=DRAW][byte drawType 0..3],
 *       S->C 0x371A snapshot, S->C 0x371F 全服获奖广播。
 */
package org.gms.net.server.handlers;

import org.gms.client.Character;
import org.gms.client.Client;
import org.gms.client.inventory.manipulator.InventoryManipulator;
import org.gms.dao.entity.WitchRewardDO;
import org.gms.net.PacketHandler;
import org.gms.net.packet.InPacket;
import org.gms.server.CashShop;
import org.gms.server.witch.WitchConfigManager;
import org.gms.util.PacketCreator;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ConcurrentHashMap;
import java.util.Map;

public final class WitchForestHandler implements PacketHandler {
    private static final Logger log = LoggerFactory.getLogger(WitchForestHandler.class);
    private static final int REQ_OPEN = 0, REQ_DRAW = 1;
    private static final Map<Integer, Integer> DRAW_COUNTS = new ConcurrentHashMap<>();

    @Override
    public void handlePacket(InPacket p, Client c) {
        WitchConfigManager.ensureLoaded();
        final Character player = c.getPlayer();
        if (player == null || p.available() <= 0) return;
        final int action = p.readByte();

        if (action == REQ_DRAW) {
            if (p.available() < 1) return;
            final int drawType = p.readByte();
            if (drawType < 0 || drawType > 3) return;
            final boolean highPool = drawType >= 2;
            // 到期/无配置/无奖项 → 不扣券，回空结果。
            if (WitchConfigManager.isExpired()) {
                c.sendPacket(PacketCreator.witchForestResult(drawType, List.of(), List.of(), List.of(),
                        player.getCashShop().getCash(CashShop.NX_CREDIT), false));
                return;
            }
            final int times = (drawType == 1 || drawType == 3) ? WitchConfigManager.tenDrawCount() : 1;
            final int costEach = WitchConfigManager.cost(highPool);
            if (costEach < 0 || times <= 0 || WitchConfigManager.draw(highPool) == null) {
                c.sendPacket(PacketCreator.witchForestResult(drawType, List.of(), List.of(), List.of(),
                        player.getCashShop().getCash(CashShop.NX_CREDIT), false));
                log.info("[WitchForest] {} draw rejected: DB config/rewards empty", player.getName());
                return;
            }
            final int total = costEach * times;
            final CashShop cs = player.getCashShop();
            if (cs.getCash(CashShop.NX_CREDIT) < total) {
                c.sendPacket(PacketCreator.witchForestResult(drawType, List.of(), List.of(), List.of(),
                        cs.getCash(CashShop.NX_CREDIT), false));
                log.info("[WitchForest] {} insufficient nx need={} have={}",
                        player.getName(), total, cs.getCash(CashShop.NX_CREDIT));
                return;
            }

            List<Integer> ids = new ArrayList<>(), qtys = new ArrayList<>(), grades = new ArrayList<>();
            boolean special = false;
            for (int i = 0; i < times; ++i) {
                WitchRewardDO e = WitchConfigManager.draw(highPool);
                if (e == null) break;
                if (e.getQty() == null || e.getItemId() == null) continue;
                if (InventoryManipulator.addById(c, e.getItemId(), e.getQty().shortValue())) {
                    ids.add(e.getItemId());
                    qtys.add(e.getQty());
                    int g = e.getGrade() == null ? 0 : e.getGrade();
                    grades.add(g);
                    if (g >= 4) special = true;
                    // 全服广播获奖（高评级才广播，避免刷屏；对齐参考端 A+/S/SS 播报）。
                    if (g >= 1) {
                        try {
                            player.getWorldServer().broadcastPacket(
                                    PacketCreator.witchForestBroadcast(player.getName(), e.getItemId(), g, highPool));
                        } catch (Exception ex) {
                            log.warn("[WitchForest] broadcast failed", ex);
                        }
                    }
                }
            }
            cs.gainCash(CashShop.NX_CREDIT, -total);
            int draws = getDraws(player) + ids.size();
            setDraws(player, draws);
            c.sendPacket(PacketCreator.witchForestResult(drawType, ids, qtys, grades,
                    cs.getCash(CashShop.NX_CREDIT), special));
            log.info("[WitchForest] {} drew type={} times={} got={} nxLeft={} special={}",
                    player.getName(), drawType, ids.size(), ids, cs.getCash(CashShop.NX_CREDIT), special);
            return;
        }

        sendState(c, player);
    }

    private static void sendState(Client c, Character player) {
        int secondsLeft = WitchConfigManager.secondsUntilEnd();
        int miracle = WitchConfigManager.miracleNow();
        WitchConfigManager.Preview pv = WitchConfigManager.preview();
        // preview() 按 pool0 的 5 档 + pool1 的 5 档顺序写入；按条目数对半拆为普通/高级。
        int normal = pv.grades.size() / 2;
        int advanced = pv.grades.size() - normal;
        c.sendPacket(PacketCreator.witchForestState(
                player.getCashShop().getCash(CashShop.NX_CREDIT), getDraws(player), secondsLeft, miracle,
                pv.itemIds, pv.grades, normal, advanced));
    }

    private static int getDraws(Character player) {
        return DRAW_COUNTS.getOrDefault(player.getId(), 0);
    }

    private static void setDraws(Character player, int value) {
        DRAW_COUNTS.put(player.getId(), value);
    }

    @Override
    public boolean validateState(Client c) {
        return true;
    }
}
