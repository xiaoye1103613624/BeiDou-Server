/*
 * 累计赞助 <累计赞助的奖励>：复用 sponsorService 档位领取（每档每角色限领一次）
 */
function start() { status = -1; action(1, 0, 0); }
function action(mode, type, selection) {
    if (mode == -1) { cm.dispose(); return; }
    if (mode == 0 && status == 0) { cm.dispose(); return; }
    if (mode == 1) status++; else status--;
    if (status == 0) {
        var ServerManager = Java.type('org.gms.manager.ServerManager');
        var ss = ServerManager.getApplicationContext().getBean("sponsorService");
        var pid = cm.getPlayer().getId();
        var total = ss.getTotalSponsor(pid);
        var configs = ss.listConfigs();
        var text = "\t\t#e#d< 累计赞助奖励 >#k#n\r\n";
        text += "当前累计赞助：#r" + total + "#k\r\n\r\n";
        if (configs.size() == 0) {
            text += "暂无赞助档位配置。\r\n"; cm.sendOk(text); cm.dispose(); return;
        }
        for (var i = 0; i < configs.size(); i++) {
            var c = configs.get(i);
            var claimed = ss.isClaimed(pid, c.getId());
            var ok = total >= c.getAmount();
            text += "#L" + i + "#" + (claimed ? "#d[已领]" : (ok ? "#b[可领]" : "#r[未达标]")) + "#k ";
            text += c.getName() + " (满" + c.getAmount() + ")#l\r\n";
        }
        cm.sendSimple(text);
    } else if (status == 1) {
        var ServerManager = Java.type('org.gms.manager.ServerManager');
        var ss = ServerManager.getApplicationContext().getBean("sponsorService");
        var configs = ss.listConfigs();
        if (selection < 0 || selection >= configs.size()) { cm.dispose(); return; }
        try {
            var msg = ss.claimReward(cm.getPlayer().getId(), configs.get(selection).getId(), cm.getPlayer());
            cm.sendOk("领取成功！" + (msg || ""));
        } catch (e) {
            cm.sendOk("领取失败：" + e);
        }
        cm.dispose();
    }
}
