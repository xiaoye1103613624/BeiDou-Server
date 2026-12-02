/*
 * 宠物购买（2026-12-02）— 脚本中心入口，金币购买宠物，显示道具图标(#i#)。
 * 商品取本端有数据与图标的宠物：String/Pet.img 有名 + Item/Pet img 有 icon。
 */
var status = -1;
var amount = -1;
// [道具id, 价格(金币), 显示名] —— 名硬编码避免 String 缺键时 #t# 显示占位号
var pets = [
    [5000060, 500000, "粉色豆（Pink Bean）"],
    [5000066, 800000, "宠物 5000066"],
    [5000762, 1200000, "奇趣宠·一阶"],
    [5000763, 1500000, "奇趣宠·二阶"],
    [5000764, 1800000, "奇趣宠·三阶"]
];
var chosen = null;

function start() {
    status = -1;
    amount = -1;
    chosen = null;
    action(1, 0, 0);
}

function action(mode, type, selection) {
    if (mode !== 1) { cm.dispose(); return; }
    status++;
    if (status === 0) {
        var sel = "#e欢迎来到宠物商店#n\r\n当前金币：" + cm.getMeso() + "\r\n请选择要购买的宠物：#b";
        for (var i = 0; i < pets.length; i++) {
            sel += "\r\n#L" + i + "##i" + pets[i][0] + "# " + pets[i][2] + "（" + pets[i][1] + " 金币）#l";
        }
        cm.sendSimple(sel);
    } else if (status === 1) {
        chosen = pets[selection];
        cm.sendGetNumber("购买 #i" + chosen[0] + "# " + chosen[2] + "，每个 " + chosen[1] + " 金币。要买几个？", 1, 1, 20);
    } else if (status === 2) {
        amount = selection;
        cm.sendYesNo("确认购买 " + amount + " 个 #i" + chosen[0] + "# " + chosen[2] + "？共需 #r" + (chosen[1] * amount) + "#k 金币。");
    } else if (status === 3) {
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
