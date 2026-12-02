/*
 * 坐骑购买（2026-12-02）— 脚本中心入口，金币购买坐骑，显示道具图标(#i#)。
 * 分「普通坐骑」(1902段，String/Eqp.img 有名) 与「时装坐骑」(1932段，有 icon 无 String 名)。
 * 数据源：wz/Character.wz/TamingMob/01902000..、01932000..007（icon 实测存在）。
 */
var status = -1;
var amount = -1;
var category = -1; // 0=普通坐骑 1=时装坐骑
// [道具id, 价格(金币), 显示名]
var normalMounts = [
    [1902000, 5000000, "猪（Hog）"],
    [1902001, 8000000, "银鬃（Silver Mane）"],
    [1902002, 10000000, "红龙（Red Draco）"],
    [1902004, 6000000, "玩具木马"],
    [1902005, 9000000, "Mimiana"]
];
// 2026-12-02 修正：时装坐骑用本端 0199 段（islot=Tm 可穿戴 / tamingMob=N / icon 存在，
// 实测 21 个），itemid=1992000..；这是本端原生坐骑时装外观重定向段（01992000 _outlink
// 指向另一坐骑 icon = 皮肤），比 1932xxx 更贴合用户点名的 0198/0199 方向。
var fashionMounts = [
    [1992000, 3000000, "时装坐骑·壹"],
    [1992001, 3000000, "时装坐骑·贰"],
    [1992002, 3200000, "时装坐骑·叁"],
    [1992003, 3200000, "时装坐骑·肆"],
    [1992004, 3500000, "时装坐骑·伍"],
    [1992005, 3500000, "时装坐骑·陆"],
    [1992006, 3800000, "时装坐骑·柒"],
    [1992007, 3800000, "时装坐骑·捌"]
];
var chosen = null;

function start() {
    status = -1;
    amount = -1;
    category = -1;
    chosen = null;
    action(1, 0, 0);
}

function action(mode, type, selection) {
    if (mode !== 1) { cm.dispose(); return; }
    status++;
    if (status === 0) {
        cm.sendSimple("#e欢迎来到坐骑商店#n\r\n当前金币：" + cm.getMeso()
            + "\r\n#L0#普通坐骑#l\r\n#L1#时装坐骑#l");
    } else if (status === 1) {
        category = selection;
        var list = category === 0 ? normalMounts : fashionMounts;
        var title = category === 0 ? "普通坐骑" : "时装坐骑";
        var sel = "选择" + title + "：#b";
        for (var i = 0; i < list.length; i++) {
            sel += "\r\n#L" + i + "##i" + list[i][0] + "# " + list[i][2] + "（" + list[i][1] + " 金币）#l";
        }
        cm.sendSimple(sel);
    } else if (status === 2) {
        var list2 = category === 0 ? normalMounts : fashionMounts;
        chosen = list2[selection];
        cm.sendGetNumber("购买 #i" + chosen[0] + "# " + chosen[2] + "，每个 " + chosen[1] + " 金币。要买几个？", 1, 1, 10);
    } else if (status === 3) {
        amount = selection;
        cm.sendYesNo("确认购买 " + amount + " 个 #i" + chosen[0] + "# " + chosen[2] + "？共需 #r" + (chosen[1] * amount) + "#k 金币。");
    } else if (status === 4) {
        var cost = chosen[1] * amount;
        if (cm.getMeso() < cost) {
            cm.sendOk("金币不足，需要 " + cost + " 金币。");
        } else if (!cm.canHold(chosen[0])) {
            cm.sendOk("背包空间不足，请先整理背包。");
        } else {
            cm.gainMeso(-cost);
            cm.gainItem(chosen[0], amount);
            cm.sendOk("购买成功！获得 " + amount + " 个 #i" + chosen[0] + "# " + chosen[2] + "。");
        }
        cm.dispose();
    }
}
