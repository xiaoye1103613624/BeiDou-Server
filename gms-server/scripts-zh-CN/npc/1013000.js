/*
 * Mir — 龙神原生转职 NPC（2001→2200→2210…→2218）
 * 等级门槛按官方龙神表：10/20/30/40/50/60/80/100/120/160。
 * 教程对话任务脚本另见 quest/22000+；本 NPC 负责等级转职主路径。
 */
var status = -1;

var ADV = [
    { from: 2001, to: 2200, lv: 10, name: "龙神一转" },
    { from: 2200, to: 2210, lv: 20, name: "龙神二转" },
    { from: 2210, to: 2211, lv: 30, name: "龙神三转" },
    { from: 2211, to: 2212, lv: 40, name: "龙神四转" },
    { from: 2212, to: 2213, lv: 50, name: "龙神五转" },
    { from: 2213, to: 2214, lv: 60, name: "龙神六转" },
    { from: 2214, to: 2215, lv: 80, name: "龙神七转" },
    { from: 2215, to: 2216, lv: 100, name: "龙神八转" },
    { from: 2216, to: 2217, lv: 120, name: "龙神九转" },
    { from: 2217, to: 2218, lv: 160, name: "龙神十转" }
];

function start() {
    status = -1;
    action(1, 0, 0);
}

function findAdvance(job, lv) {
    for (var i = 0; i < ADV.length; i++) {
        if (ADV[i].from == job && lv >= ADV[i].lv) {
            return ADV[i];
        }
    }
    return null;
}

function action(mode, type, selection) {
    if (mode == -1) {
        cm.dispose();
        return;
    }
    if (mode == 0 && status == 0) {
        cm.dispose();
        return;
    }
    if (mode == 1) {
        status++;
    } else {
        status--;
    }

    var job = cm.getJob();
    var lv = cm.getPlayerStat("LVL");
    var adv = findAdvance(job, lv);

    if (status == 0) {
        if (adv == null) {
            if (job == 2001 || (job >= 2200 && job <= 2218)) {
                cm.sendOk("继续修炼吧，主人。当前职业 " + job + "，等级 " + lv + "。");
            } else {
                cm.sendOk("……你不是龙神一族。");
            }
            cm.dispose();
            return;
        }
        cm.sendYesNo("主人，感觉到力量在涌动。要进行#b" + adv.name + "#k（" + adv.from + " → " + adv.to + "）吗？需要等级 ≥ " + adv.lv + "。");
        return;
    }

    if (status == 1) {
        adv = findAdvance(cm.getJob(), cm.getPlayerStat("LVL"));
        if (adv == null) {
            cm.sendOk("现在还不能转职。");
            cm.dispose();
            return;
        }
        cm.changeJob(adv.to);
        cm.sendOk("转职完成：#b" + adv.name + "#k。新的力量属于你。");
        cm.dispose();
    }
}
