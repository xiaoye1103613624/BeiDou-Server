/*
 * 每日赞助 <每日赞助后都可以领取>：当日赞助积分分档领礼包（借 20dalu 每日赞助.js 原型）
 * BossLog "每日赞助" 当日清零，按 10/30/50/100 元档位领取
 */
var TIERS = [10, 30, 50, 100];
function start() { status = -1; action(1, 0, 0); }
function action(mode, type, selection) {
    if (mode == -1) { cm.dispose(); return; }
    if (mode == 0 && status == 0) { cm.dispose(); return; }
    if (mode == 1) status++; else status--;
    if (status == 0) {
        var today = getExtVal(cm, "每日赞助", true);
        var text = "\t\t#e#d< 每日赞助 >#k#n\r\n";
        text += "今日赞助：#r" + today + "#d元#k\r\n\r\n";
        for (var i = 0; i < TIERS.length; i++) {
            var key = "每日赞助礼包" + TIERS[i];
            var got = getExtVal(cm, key, true) > 0;
            text += "#L" + i + "#" + (got ? "#d[已领]" : (today >= TIERS[i] ? "#b[可领]" : "#r[未达标]")) + "#k ";
            text += "每日赞助满" + TIERS[i] + "元礼包#l\r\n";
        }
        cm.sendSimple(text);
    } else if (status == 1) {
        if (selection < 0 || selection >= TIERS.length) { cm.dispose(); return; }
        var tier = TIERS[selection];
        var key = "每日赞助礼包" + tier;
        if (getExtVal(cm, "每日赞助", true) < tier) {
            cm.sendOk("今日赞助未达 " + tier + " 元。"); cm.dispose(); return;
        }
        if (getExtVal(cm, key, true) > 0) {
            cm.sendOk("该礼包今日已领取。"); cm.dispose(); return;
        }
        // 奖励：点券 = 档位*1000，金币 = 档位*10万（可在后台调整）
        cm.getPlayer().getCashShop().gainCash(1, tier * 1000);
        cm.gainMeso(tier * 100000);
        setExtVal(cm, key, 1, true);
        cm.sendOk("成功领取每日赞助满" + tier + "元礼包：点券" + (tier*1000) + "，金币" + (tier*100000) + "！");
        cm.dispose();
    }
}

/** s9 适配：扩展值替代 BossLog（daily=true 每日复位，false 每周复位） */
function getExtVal(cm, key, isDaily) {
    var v = cm.getCharacterExtendValue(key, isDaily);
    return (v == null || v == "") ? 0 : parseInt(v);
}
function setExtVal(cm, key, val, isDaily) {
    cm.saveOrUpdateCharacterExtendValue(key, String(val), isDaily);
}
