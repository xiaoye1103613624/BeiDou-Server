/*
 * BeiDou-Server — 高版本远征 Boss：戴米安 普通模式（从 v197 BossDemian_NORMAL.js 适配 s9 API）
 * 源：E:\download\冒险岛TMS280\197\...\server197\脚本\event\BossDemian_NORMAL.js（153 行）
 * 适配日期：2026-12-07
 *
 * 源脚本地图 350160200/350160240（世界树顶端），怪 8880111（戴米安二阶段）。
 * 一阶段 -> 二阶段状态机（allMonstersDead -> warpNext）保留；
 * v197 专有 API（setReviveCount/getReviveCount/DeathRevive/HealPlayer/getMapFactoryMap/setPQLog/getMobsSize）
 * 在 s9 不存在，按 s9 PinkBeanBattle.js 范式替换：
 *   - eim.getInstanceMap(id).resetPQ(level) 替代 setInstanceMap
 *   - eim.disposeIfPlayerBelow / changeMap(105300303) 处理死亡
 *   - s9 无复活次数系统：死亡直接送回休息地图（与原版行为近似，差异如实记录）
 * 本脚本仅完成"进场 + 阶段切换 + 超时清理"，伤害/掉落审计由服务端 Monster/Expedition 链承接。
 */

var eventTime = 30;          // 分钟（源 TimeA = 30 * 60 * 1000）
var entryMap = 350160200;    // 世界树顶端（阶段1）
var bossMap = 350160240;     // 世界树顶端（阶段2）
var exitMap = 105300303;     // 源脚本 playerRevive 的回城图
var bossMob = 8880111;       // 戴米安（源脚本 monsterValue 的二阶段怪）

function init() {
    em.setProperty("state", "0");
    em.setProperty("leader", "true");
}

function setup(channel) {
    em.setProperty("state", "1");
    em.setProperty("leader", "true");
    var eim = em.newInstance("BossDemian_NORMAL" + channel);
    eim.setProperty("state", "1");
    eim.setProperty("channel", channel);
    eim.setProperty("MiA", "0");
    eim.setProperty("MiX", "0");

    var level = 1;
    var map1 = eim.getInstanceMap(entryMap);
    var map2 = eim.getInstanceMap(bossMap);
    map1.resetPQ(level);
    map2.resetPQ(level);
    // resetPQ 会清怪；按源脚本语义在 setup 阶段不预刷 boss，
    // 到达阶段1地图后由 allMonstersDead/monsterValue 推进（s9 无 spawnNpc 等价依赖，保持最小链路）。
    eim.startEventTimer(eventTime * 60000);
    return eim;
}

function playerEntry(eim, player) {
    var map = eim.getMapInstance(entryMap);
    player.changeMap(map, map.getPortal(0));
}

function changedMap(eim, player, mapid) {
    if (mapid !== entryMap && mapid !== bossMap) {
        eim.unregisterPlayer(player);
        if (eim.disposeIfPlayerBelow(0, 0)) {
            em.setProperty("state", "0");
            em.setProperty("leader", "true");
        }
    }
}

function monsterValue(eim, mobId) {
    if (mobId === bossMob) {
        // 记录击杀时的剩余分钟/秒（源脚本 :50-52）
        var left = eim.getTimeLeft();
        eim.setProperty("MiA", Math.floor(left / 60000));
        eim.setProperty("MiX", Math.floor((left % 60000) / 1000));
        eim.startEventTimer(1000 * 60 * 5);
    }
    return 1;
}

function allMonstersDead(eim) {
    var state = em.getProperty("state");
    if (state === "1") {
        em.setProperty("state", "2");
        eim.schedule("warpNext", 2700);
    } else if (state === "2") {
        em.setProperty("state", "3");
    }
}

function warpNext(eim) {
    var state = parseInt(em.getProperty("state"), 10);
    var map = eim.getMapInstance(state - 1);
    var players = eim.getPlayers();
    for (var i = 0; i < players.size(); i++) {
        players.get(i).changeMap(map, map.getPortal(0));
    }
}

function playerDead(eim, player) {
    // 源脚本有 5 次复活（setReviveCount/DeathRevive），s9 无等价 API；
    // 保守处理：死亡送回休息地图，由 eim 统一清理（差异如实记录）。
    var map = em.getChannelServer().getMapFactory().getMap(exitMap);
    player.changeMap(map, map.getPortal(0));
}

function playerRevive(eim, player) {
    playerDead(eim, player);
    return true;
}

function playerDisconnected(eim, player) {
    return 0;
}

function scheduledTimeout(eim) {
    eim.disposeIfPlayerBelow(100, exitMap);
    em.setProperty("state", "0");
    em.setProperty("leader", "true");
}

function playerExit(eim, player) {
    eim.unregisterPlayer(player);
    if (eim.disposeIfPlayerBelow(0, 0)) {
        em.setProperty("state", "0");
        em.setProperty("leader", "true");
    }
}

function leftParty(eim, player) {
    eim.unregisterPlayer(player);
    if (eim.disposeIfPlayerBelow(0, 0)) {
        em.setProperty("state", "0");
        em.setProperty("leader", "true");
    }
}

function clearPQ(eim) {
    scheduledTimeout(eim);
}

function disbandParty(eim) {}
function playerUnregistered(eim, player) {}
function changedLeader(eim, leader) {}
function cancelSchedule() {}
function dispose(eim) {}
function pickUpItem(eim, player, itemID) {}
