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
 * @description 高版本BOSS传送（脚本中心 9900001 子脚本）
 * 数据权威：TMS280 WZ_JSON_TW String/Mob.json + Mob/<id>.json（id/name/level/maxHP）
 * 门口地图：目前仅咖凌(8880837)有据 = 410007024 竹筍歇息的冬天（小册子任务38398 + 本地Map.json双源）。
 * 其余 boss 门口地图未取证，选择后提示"门口待补"，不假造传送目标。
 *
 * 头像说明：服务端脚本引擎无 mob 头像 API（#i 是道具图标、#f 是 UI 图片），
 * 故用 #o<mobid># 让客户端渲染 boss 名称 + #fUI/UIWindow.img/MobGage/...# 通用 boss 图标替代。
 * 真机表现未验。
 */

var BOSS = [
    // {id, name, level, hp, lobbyMap, lobbyPortal, note}
    {id: 8880837, name: "咖凌", lv: 285, hp: "2,100,000,000", map: 410007024, portal: "sp", note: "竹筍歇息的冬天 ●门口"},
    {id: 8880842, name: "暴走的咖凌", lv: 285, hp: "2,100,000,000", map: 410007024, portal: "sp", note: "竹筍歇息的冬天 ●门口(复用)"},
    {id: 8880600, name: "受選的賽蓮", lv: 275, hp: "2,100,000,000", map: 0, note: "门口地图待补"},
    {id: 8880800, name: "監視者卡洛斯", lv: 275, hp: "2,100,000,000", map: 0, note: "门口地图待补"},
    {id: 8880502, name: "黑魔法師", lv: 275, hp: "隐藏", map: 0, note: "门口地图待补"},
    {id: 8880100, name: "戴米安", lv: 210, hp: "隐藏", map: 0, note: "门口地图待补"},
    {id: 8880300, name: "威爾", lv: 250, hp: "隐藏", map: 0, note: "门口地图待补"},
    {id: 8880000, name: "梅格耐斯", lv: 190, hp: "2,000,000,000", map: 0, note: "门口地图待补"},
    {id: 8880830, name: "窮奇", lv: 285, hp: "2,100,000,000", map: 0, note: "门口地图待补(咖凌三险)"},
    {id: 8880831, name: "檮杌", lv: 285, hp: "2,100,000,000", map: 0, note: "门口地图待补(咖凌三险)"},
    {id: 8880832, name: "混沌", lv: 285, hp: "2,100,000,000", map: 0, note: "门口地图待补(咖凌三险)"}
];

var status = -1;
var sel = -1;

function start() { action(1, 0, 0); }

function action(mode, type, selection) {
    if (mode === -1) { cm.dispose(); return; }
    if (status === -1 && mode !== 1) { cm.dispose(); return; }
    status++;

    if (status === 0) {
        var text = "#e#r高版本 BOSS 传送#k#n\r\n";
        text += "#fUI/UIWindow.img/MobGage/gauge# \r\n";
        text += "选择 BOSS 传送到门口/等候大厅：\r\n\r\n";
        for (var i = 0; i < BOSS.length; i++) {
            var b = BOSS[i];
            text += "#L" + i + "##o" + b.id + "# Lv." + b.lv + " HP:" + b.hp + "  (" + b.note + ")#l\r\n";
        }
        cm.sendSimple(text);
    } else if (status === 1) {
        sel = selection;
        var b = BOSS[sel];
        if (!b) { cm.dispose(); return; }
        if (!b.map || b.map <= 0) {
            cm.sendOk("#o" + b.id + "# 的门口地图尚未取证，暂不传送（避免送到错误地图）。\r\n可先选择已开放的咖凌。");
            cm.dispose();
            return;
        }
        cm.sendYesNo("传送到 #o" + b.id + "# 门口：" + b.note + "？\r\n到达后请按原生流程进入（NPC/传送点）。");
    } else if (status === 2) {
        var b2 = BOSS[sel];
        if (mode === 1) {
            cm.getPlayer().saveLocation("FREE_MARKET");
            cm.warp(b2.map, b2.portal || "sp");
            cm.sendOk("已传送到 #o" + b2.id + "# 门口：" + b2.note + "。");
        } else {
            cm.sendOk("已取消。");
        }
        cm.dispose();
    }
}
