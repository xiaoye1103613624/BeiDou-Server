/*
 * 战令等级奖励领取（免费/付费双轨，每级每轨限领一次）
 */
function start() { status = -1; action(1, 0, 0); }
function action(mode, type, selection) {
    if (mode == -1) { cm.dispose(); return; }
    if (mode == 0 && status == 0) { cm.dispose(); return; }
    if (mode == 1) status++; else status--;
    if (status == 0) {
        var ServerManager = Java.type('org.gms.manager.ServerManager');
        var bps = ServerManager.getApplicationContext().getBean("battlePassService");
        var levels = bps.listLevelViews(cm.getPlayer().getId());
        var text = "\t\t#e#d< 战令等级奖励 >#k#n\r\n\r\n";
        for (var i = 0; i < levels.size(); i++) {
            var lv = levels.get(i);
            text += "#L" + (i*2) + "#" + (lv.freeClaimed ? "#d[已领]" : (lv.reached ? "#b[可领]" : "#r[未达标]")) + "#k Lv" + lv.level + " 免费#l  ";
            text += "#L" + (i*2+1) + "#" + (lv.premiumClaimed ? "#d[已领]" : (lv.premiumUnlocked && lv.reached ? "#b[可领]" : "#r[锁定]")) + "#k 付费#l\r\n";
        }
        cm.sendSimple(text);
    } else if (status == 1) {
        var ServerManager = Java.type('org.gms.manager.ServerManager');
        var bps = ServerManager.getApplicationContext().getBean("battlePassService");
        var levels = bps.listLevelViews(cm.getPlayer().getId());
        var idx = Math.floor(selection / 2);
        var track = (selection % 2 == 0) ? "free" : "premium";
        if (idx < 0 || idx >= levels.size()) { cm.dispose(); return; }
        try {
            var msg = bps.claimReward(cm.getPlayer().getId(), levels.get(idx).level, track, cm.getPlayer());
            cm.sendOk("领取成功！" + (msg || ""));
        } catch (e) {
            cm.sendOk("领取失败：" + e);
        }
        cm.dispose();
    }
}
