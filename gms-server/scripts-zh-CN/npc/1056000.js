/*
 * Lady Syl / 希尔 — 双刀原生转职 NPC（独立创角 job=4 落教程图后的 430–432 主链）
 * 证据：192 Quest Check 2623/2638/2642 npc=1056000；等级门槛 10/20/30/55 对齐官方双刀表。
 * 本端无 subcategory 字段，改以 getJob()+等级判定（CREATE_CHAR job=4 → BEGINNER(0)）。
 */
var status = -1;

function start() {
    status = -1;
    action(1, 0, 0);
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

    if (status == 0) {
        if (job == 0 && lv >= 10) {
            cm.sendYesNo("你看起来很有潜力……愿意成为#b见习刀客(430)#k吗？将获得短刀与入门指导。");
        } else if (job == 430 && lv >= 20) {
            cm.sendYesNo("修炼得不错。要晋升为#b双刀客(431)#k吗？");
        } else if (job == 431 && lv >= 30) {
            cm.sendYesNo("你的刀法已成形。要晋升为#b双刀侠(432)#k吗？");
        } else if (job == 432 && lv >= 55) {
            cm.sendOk("更高阶的晋升请去找#b阿里山(2020011)#k / 相关任务链继续（433）。");
            cm.dispose();
        } else if (job >= 430 && job <= 434) {
            cm.sendOk("继续磨练刀法吧。当前职业：" + job + "，等级：" + lv + "。");
            cm.dispose();
        } else {
            cm.sendOk("这里是双刀隐秘花园。只有走双刀之路的新人，我才会指点。");
            cm.dispose();
        }
        return;
    }

    if (status == 1) {
        if (job == 0 && lv >= 10) {
            cm.changeJob(430);
            cm.resetStats(4, 25, 4, 4);
            if (cm.canHold(1342000)) {
                cm.gainItem(1342000, 1);
            }
            cm.sendOk("从今天起，你就是#b见习刀客#k。善用副手短刀。");
        } else if (job == 430 && lv >= 20) {
            cm.changeJob(431);
            cm.sendOk("晋升完成：#b双刀客#k。");
        } else if (job == 431 && lv >= 30) {
            cm.changeJob(432);
            if (cm.canHold(1132021)) {
                cm.gainItem(1132021, 1);
            }
            cm.sendOk("晋升完成：#b双刀侠#k。");
        }
        cm.dispose();
    }
}
