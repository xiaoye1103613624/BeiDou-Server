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
    // 82个高版本boss；map=0=门口地图未取证(选择后提示不假造传送)
    {id: 8880000, name: "梅格耐斯", lv: 0, hp: "隐藏", map: 0, note: "门口待补·资源已在live"},
    {id: 8880001, name: "梅格耐斯的靈魂", lv: 0, hp: "隐藏", map: 0, note: "门口待补·资源已在live"},
    {id: 8880004, name: "貝代洛斯", lv: 0, hp: "隐藏", map: 0, note: "门口待补·资源已在live"},
    {id: 8880005, name: "貝代洛斯的靈魂", lv: 0, hp: "隐藏", map: 0, note: "门口待补·资源已在live"},
    {id: 8880006, name: "勝利者", lv: 0, hp: "隐藏", map: 0, note: "门口待补·资源已在live"},
    {id: 8880007, name: "勝利者的靈魂", lv: 0, hp: "隐藏", map: 0, note: "门口待补·资源已在live"},
    {id: 8880008, name: "特雷格洛", lv: 0, hp: "隐藏", map: 0, note: "门口待补·资源已在live"},
    {id: 8880009, name: "特雷格洛的靈魂", lv: 0, hp: "隐藏", map: 0, note: "门口待补·资源已在live"},
    {id: 8880100, name: "戴米安", lv: 0, hp: "隐藏", map: 0, note: "门口待补·资源已在live"},
    {id: 8880102, name: "暗影區", lv: 0, hp: "隐藏", map: 0, note: "门口待补·资源已在live"},
    {id: 8880140, name: "夢中的露希妲", lv: 0, hp: "隐藏", map: 0, note: "门口待补·资源已在live"},
    {id: 8880150, name: "露希妲", lv: 0, hp: "隐藏", map: 0, note: "门口待补·资源已在live"},
    {id: 8880156, name: "最後的音樂盒", lv: 0, hp: "隐藏", map: 0, note: "门口待补·资源已在live"},
    {id: 8880157, name: "惡夢毒菇菇", lv: 0, hp: "隐藏", map: 0, note: "门口待补·资源已在live"},
    {id: 8880158, name: "惡夢之花", lv: 0, hp: "隐藏", map: 0, note: "门口待补·资源已在live"},
    {id: 8880160, name: "惡夢石巨人", lv: 0, hp: "隐藏", map: 0, note: "门口待补·资源已在live"},
    {id: 8880162, name: "束縛之花", lv: 0, hp: "隐藏", map: 0, note: "门口待补·资源已在live"},
    {id: 8880165, name: "惡夢蝴蝶", lv: 0, hp: "隐藏", map: 0, note: "门口待补·资源已在live"},
    {id: 8880166, name: "惡夢花", lv: 0, hp: "隐藏", map: 0, note: "门口待补·资源已在live"},
    {id: 8880180, name: "惡夢的石巨人", lv: 0, hp: "隐藏", map: 0, note: "门口待补·资源已在live"},
    {id: 8880190, name: "夢境的露希妲", lv: 0, hp: "隐藏", map: 0, note: "门口待补·资源已在live"},
    {id: 8880197, name: "音樂盒", lv: 0, hp: "隐藏", map: 0, note: "门口待补·资源已在live"},
    {id: 8880200, name: "卡翁", lv: 0, hp: "隐藏", map: 0, note: "门口待补·资源已在live"},
    {id: 8880201, name: "雨刷", lv: 0, hp: "隐藏", map: 0, note: "门口待补·资源已在live"},
    {id: 8880202, name: "葛雷博士", lv: 0, hp: "隐藏", map: 0, note: "门口待补·资源已在live"},
    {id: 8880300, name: "威爾", lv: 0, hp: "隐藏", map: 0, note: "门口待补·资源已在live"},
    {id: 8880305, name: "注視的眼睛", lv: 0, hp: "隐藏", map: 0, note: "门口待补·资源已在live"},
    {id: 8880306, name: "深淵的屏障", lv: 0, hp: "隐藏", map: 0, note: "门口待补·资源已在live"},
    {id: 8880310, name: "投射在鏡面上的威爾", lv: 0, hp: "隐藏", map: 0, note: "门口待补·资源已在live"},
    {id: 8880313, name: "蜘蛛的腳", lv: 0, hp: "隐藏", map: 0, note: "门口待补·资源未移"},
    {id: 8880314, name: "注視的瞳孔", lv: 0, hp: "隐藏", map: 0, note: "门口待补·资源未移"},
    {id: 8880315, name: "暗之執行者", lv: 0, hp: "隐藏", map: 0, note: "门口待补·资源已在live"},
    {id: 8880321, name: "巨大蜘蛛的腳", lv: 0, hp: "隐藏", map: 0, note: "门口待补·资源已在live"},
    {id: 8880400, name: "真‧希拉的幻影", lv: 0, hp: "隐藏", map: 0, note: "门口待补·资源已在live"},
    {id: 8880401, name: "黑暗之手", lv: 0, hp: "隐藏", map: 0, note: "门口待补·资源已在live"},
    {id: 8880402, name: "黑暗氣息", lv: 0, hp: "隐藏", map: 0, note: "门口待补·资源已在live"},
    {id: 8880403, name: "死靈史烏", lv: 0, hp: "隐藏", map: 0, note: "门口待补·资源已在live"},
    {id: 8880404, name: "死靈戴米安", lv: 0, hp: "隐藏", map: 0, note: "门口待补·资源已在live"},
    {id: 8880405, name: "真‧希拉", lv: 0, hp: "隐藏", map: 0, note: "门口待补·资源已在live"},
    {id: 8880415, name: "弱化的真‧希拉", lv: 0, hp: "隐藏", map: 0, note: "门口待补·资源已在live"},
    {id: 8880420, name: "慾望的現身", lv: 0, hp: "隐藏", map: 0, note: "门口待补·资源已在live"},
    {id: 8880500, name: "創造的伊恩", lv: 0, hp: "隐藏", map: 0, note: "门口待补·资源已在live"},
    {id: 8880501, name: "破壞的雅達巴特", lv: 0, hp: "隐藏", map: 0, note: "门口待补·资源已在live"},
    {id: 8880502, name: "黑魔法師", lv: 0, hp: "隐藏", map: 0, note: "门口待补·资源已在live"},
    {id: 8880505, name: "創造與破壞的騎士", lv: 0, hp: "隐藏", map: 0, note: "门口待补·资源已在live"},
    {id: 8880506, name: "赤紅閃電", lv: 0, hp: "隐藏", map: 0, note: "门口待补·资源已在live"},
    {id: 8880507, name: "慟哭的障壁", lv: 0, hp: "隐藏", map: 0, note: "门口待补·资源已在live"},
    {id: 8880509, name: "卡麥爾", lv: 0, hp: "隐藏", map: 0, note: "门口待补·资源已在live"},
    {id: 8880513, name: "伊恩的靈魂", lv: 0, hp: "隐藏", map: 0, note: "门口待补·资源已在live"},
    {id: 8880514, name: "雅達巴特的靈魂", lv: 0, hp: "隐藏", map: 0, note: "门口待补·资源已在live"},
    {id: 8880515, name: "黑魔法師的靈魂", lv: 0, hp: "隐藏", map: 0, note: "门口待补·资源已在live"},
    {id: 8880518, name: "創世之卵", lv: 0, hp: "隐藏", map: 0, note: "门口待补·资源已在live"},
    {id: 8880600, name: "受選的賽蓮", lv: 0, hp: "隐藏", map: 0, note: "门口待补·资源已在live"},
    {id: 8880605, name: "奈洛塔現身", lv: 0, hp: "隐藏", map: 0, note: "门口待补·资源已在live"},
    {id: 8880606, name: "奈洛塔的力量", lv: 0, hp: "隐藏", map: 0, note: "门口待补·资源已在live"},
    {id: 8880611, name: "火焰屏障", lv: 0, hp: "隐藏", map: 0, note: "门口待补·资源已在live"},
    {id: 8880614, name: "受選的賽蓮的寶箱", lv: 0, hp: "隐藏", map: 0, note: "门口待补·资源已在live"},
    {id: 8880700, name: "守護天使綠水靈", lv: 0, hp: "隐藏", map: 0, note: "门口待补·资源已在live"},
    {id: 8880702, name: "熔岩綠水靈", lv: 0, hp: "隐藏", map: 0, note: "门口待补·资源已在live"},
    {id: 8880704, name: "搗蛋鬼綠水靈", lv: 0, hp: "隐藏", map: 0, note: "门口待补·资源已在live"},
    {id: 8880705, name: "惡魔水靈", lv: 0, hp: "隐藏", map: 0, note: "门口待补·资源已在live"},
    {id: 8880706, name: "金綠水靈", lv: 0, hp: "隐藏", map: 0, note: "门口待补·资源已在live"},
    {id: 8880707, name: "浪漫主義者綠水靈", lv: 0, hp: "隐藏", map: 0, note: "门口待补·资源已在live"},
    {id: 8880708, name: "光環綠水靈", lv: 0, hp: "隐藏", map: 0, note: "门口待补·资源已在live"},
    {id: 8880725, name: "綠水靈的寶箱", lv: 0, hp: "隐藏", map: 0, note: "门口待补·资源已在live"},
    {id: 8880800, name: "監視者卡洛斯", lv: 0, hp: "隐藏", map: 0, note: "门口待补·资源已在live"},
    {id: 8880808, name: "監視者卡洛斯的寶箱", lv: 0, hp: "隐藏", map: 0, note: "门口待补·资源已在live"},
    {id: 8880810, name: "監視者的爪牙", lv: 0, hp: "隐藏", map: 0, note: "门口待补·资源已在live"},
    {id: 8880820, name: "淪陷的監視者卡洛斯", lv: 0, hp: "隐藏", map: 0, note: "门口待补·资源已在live"},
    {id: 8880830, name: "窮奇", lv: 0, hp: "隐藏", map: 0, note: "门口待补·资源已在live"},
    {id: 8880831, name: "檮杌", lv: 0, hp: "隐藏", map: 0, note: "门口待补·资源已在live"},
    {id: 8880832, name: "混沌", lv: 0, hp: "隐藏", map: 0, note: "门口待补·资源已在live"},
    {id: 8880836, name: "撕裂的春天", lv: 0, hp: "隐藏", map: 0, note: "门口待补·资源已在live"},
    {id: 8880837, name: "咖凌", lv: 0, hp: "隐藏", map: 410007024, portal: "sp", note: "●门口(410007024)"},
    {id: 8880839, name: "環繞死亡的窮奇", lv: 0, hp: "隐藏", map: 0, note: "门口待补·资源已在live"},
    {id: 8880840, name: "環繞死亡的檮杌", lv: 0, hp: "隐藏", map: 0, note: "门口待补·资源已在live"},
    {id: 8880841, name: "環繞死亡的混沌", lv: 0, hp: "隐藏", map: 0, note: "门口待补·资源已在live"},
    {id: 8880842, name: "暴走的咖凌", lv: 0, hp: "隐藏", map: 410007024, portal: "sp", note: "●门口(410007024)"},
    {id: 8880845, name: "再次綻放的和平", lv: 0, hp: "隐藏", map: 0, note: "门口待补·资源已在live"},
    {id: 8880850, name: "失去光明的夏天的檮杌", lv: 0, hp: "隐藏", map: 0, note: "门口待补·资源已在live"},
    {id: 8880851, name: "失去色彩的秋天的混沌", lv: 0, hp: "隐藏", map: 0, note: "门口待补·资源已在live"},
    {id: 8880852, name: "殘酷的冬天的咖凌", lv: 0, hp: "隐藏", map: 0, note: "门口待补·资源已在live"},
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
