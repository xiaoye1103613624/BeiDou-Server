/*
 * BeiDou-Server — 高版本远征 Boss 统一挑战入口（NPC 9900002）
 * 2026-12-07 创建：先挂戴米安 NORMAL/HARD 两项验证链路；
 * 后续按"从低到高"逐个追加（每项 = event 脚本名 + 显示名 + 等级）。
 * 范式来源：scripts/npc/1012112.js:63-81（em.startInstance），cm.getEventManager 见
 * AbstractPlayerInteraction.java:193-194。
 */

// 挑战列表：从低到高配置（等级升序；后续加项只在这里追加一行）
var bosses = [
    { name: "戴米安（普通）", event: "BossDemian_NORMAL", level: 210 }
    // 后续按"从低到高"逐项追加：{ name, event, level }（event 脚本就绪后再挂）
];

var status = -1;

function start() {
    status = -1;
    action(1, 0, 0);
}

function action(mode, type, selection) {
    if (mode === -1) {
        cm.dispose();
        return;
    }
    if (mode === 0) {
        cm.dispose();
        return;
    }
    status++;
    if (status === 0) {
        var text = "#e#b高版本远征 Boss 挑战入口#k#n\r\n按难度从低到高：\r\n";
        for (var i = 0; i < bosses.length; i++) {
            text += "#L" + i + "#" + bosses[i].name + "（Lv." + bosses[i].level + "）#l\r\n";
        }
        cm.sendSimple(text);
    } else if (status === 1) {
        if (cm.getParty() == null) {
            cm.sendOk("需要组队才能进入远征。");
            cm.dispose();
            return;
        }
        if (!cm.isLeader()) {
            cm.sendOk("请让队长来开启挑战。");
            cm.dispose();
            return;
        }
        var boss = bosses[selection];
        var em = cm.getEventManager(boss.event);
        if (em == null) {
            cm.sendOk("该挑战尚未开放：" + boss.event);
            cm.dispose();
            return;
        }
        if (!em.startInstance(cm.getParty(), cm.getPlayer().getMap(), 1)) {
            cm.sendOk("已有人正在挑战 " + boss.name + "，请稍后再试或换频道。");
        }
        cm.dispose();
    }
}
