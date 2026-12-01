/*
    This file is part of the HeavenMS MapleStory Server
    Copyleft (L) 2016 - 2019 RonanLana

    This program is free software: you can redistribute it and/or modify
    it under the terms of the GNU Affero General Public License as
    published by the Free Software Foundation version 3 as published by
    the Free Software Foundation.

    This program is distributed in the hope that it will be useful,
    but WITHOUT ANY WARRANTY; without even the implied warranty of
    MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
    GNU Affero General Public License for more details.
*/

/**
 * @author: agent (TMS282.5 boss variant port, 2026-12-01)
 * @event: Kaling Variant 8880838 — MINIMAL TEMPLATE (NOT verified in-game)
 *
 * 来源与证据：
 * - 8880838 info 31 字段来自 280 JSON dump（WZ_JSON_TW/Mob/8880838.json），
 *   服务端 mob XML 见同目录 8880838.img.xml（level 285 / maxHP 21亿 / boss 1）。
 * - API 范式照抄 PinkBeanBattle.js:113-115 / :266（LifeFactory.getMonster +
 *   spawnMonsterOnGroundBelow + spawnItemDrop）。
 * - ⚠️ 目标地图 ID 未取证：服务端 scripts/java grep 8880837/8880838/Karing = 0 命中，
 *   资源差集只给"咖凌变体缺 31 个"未给 8880838 专属地图 ID。
 *   因此地图 ID 由调用方（GM 脚本/事件入口）传入，不硬编码假 ID。
 * - ⚠️ 掉落物品 ID 未取证（dump 无 drops 节点），下方 dropIds 为空数组，
 *   未编造掉落。
 */

// === EventScriptManager.init() 启动时强制调用；缺此方法报 NoSuchMethodException: init ===
function init() {
    // 本脚本只提供 GM 测试用 spawn 工具，无事件大厅/报名逻辑。
}

// === 事件运行时生命周期：照 PinkBeanBattle.js 签名给全空实现，避免被调到时 NoSuchMethod ===
function getMaxLobbies() { return 1; }
function setEventRequirements() {}
function setEventExclusives(eim) {}
function setEventRewards(eim) {}
function afterSetup(eim) {}
function playerEntry(eim, player) {}
function playerExit(eim, player) {}
function playerDisconnected(eim, player) {}
function playerLeft(eim, player) {}
function leftParty(eim, player) {}
function disbandParty(eim) {}
function changedMap(eim, player, mapid) {}
function changedLeader(eim, leader) {}
function scheduledTimeout(eim) {}
function timeOut(eim) {}
function playerDead(eim, player) {}
function playerRevive(eim, player) {}
function monsterRevive(eim, mob) {}
function monsterValue(eim, mobId) { return 1; }
function monsterKilled(mob, eim) {}
function allMonstersDead(eim) {}
function clearPQ(eim) {}
function end(eim) {}
function dispose(eim) {}

function setup(channel, mapId, spawnX, spawnY) {
    // mapId/spawnX/spawnY 由调用方传入；未传则拒绝启动，避免 spawn 到错误地图。
    if (mapId == null || mapId <= 0) {
        print("[KaringBattle] mapId not provided; abort spawn to avoid wrong map.");
        return;
    }
    var x = (spawnX == null) ? 0 : spawnX;
    var y = (spawnY == null) ? 0 : spawnY;

    var map = eim ? eim.getInstanceMap(mapId) : null;
    if (map == null) {
        print("[KaringBattle] cannot resolve map " + mapId + "; abort.");
        return;
    }

    var mob = LifeFactory.getMonster(8880838);
    // 注：8880838 变体只有 attack5 有真实像素，其余动作复用主形态 8880837；
    // 客户端 img 须与 8880837 同时在场（8880837 已在 live）。
    map.spawnMonsterOnGroundBelow(mob, new Point(x, y));
    print("[KaringBattle] spawned 8880838 on map " + mapId + " at (" + x + "," + y + ")");
}

function onMobDeath(mob, killer) {
    // 掉落条目待取证：280 dump 无 drops 节点，不编造 itemId。
    // 确认后按 PinkBeanBattle.js:266 范式补：
    //   var itemObj = LifeFactory.getDrop(itemId, qty);
    //   mob.getMap().spawnItemDrop(mob, killer, itemObj, mob.getPosition(), true, true);
    var dropIds = [];
    print("[KaringBattle] 8880838 died; drop table pending (" + dropIds.length + " entries).");
}

// 未验证：真机 spawn/掉落/AI 阶段状态机、8880838 专属地图 ID、掉落物品 ID。
