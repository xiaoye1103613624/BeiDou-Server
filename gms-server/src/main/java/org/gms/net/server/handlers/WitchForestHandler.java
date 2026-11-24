/*
 * WitchForestHandler — 魔女森林抽奖（配置 DB 化 2026-11-21）。
 * Wire: C->S 0x3719 [byte action: 0=OPEN,1=DRAW][byte drawType 0..3],
 *       S->C 0x371A snapshot.
 * 消耗/奖项/奇迹时间/周期全部来自 WitchConfigManager（DB 权威，Web 可配，时段轮换）。
 * 严格 DB 语义：无配置或无奖项时 DRAW 不扣券、回"暂无奖励"空结果包。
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
            final int times = (drawType == 1 || drawType == 3) ? WitchConfigManager.tenDrawCount() : 1;
            final int costEach = WitchConfigManager.cost(highPool);
            // 严格 DB 语义：无配置 / 无奖项 → 不扣券、回空结果。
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
                if (e == null) break; // 极端：本轮抽奖途中配置被清空
                if (e.getQty() == null || e.getItemId() == null) continue;
                if (InventoryManipulator.addById(c, e.getItemId(), e.getQty().shortValue())) {
                    ids.add(e.getItemId());
                    qtys.add(e.getQty());
                    grades.add(e.getGrade() == null ? 0 : e.getGrade());
                    if (e.getGrade() != null && e.getGrade() >= 4) special = true;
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
        int secondsLeft = WitchConfigManager.secondsToNextCycle();
        int miracle = WitchConfigManager.miracleNow();
        c.sendPacket(PacketCreator.witchForestState(
                player.getCashShop().getCash(CashShop.NX_CREDIT), getDraws(player), secondsLeft, miracle));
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
