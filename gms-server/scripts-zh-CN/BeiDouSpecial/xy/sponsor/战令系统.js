/*
 * 战令系统 <每月必买，奖励超高>：完整赛季节制
 * 赛季/等级/双轨奖励由 Web 后台配置（xy_battlepass_*），赞助充值自动折算战令经验
 */
function start() { status = -1; action(1, 0, 0); }
function action(mode, type, selection) {
    if (mode == -1) { cm.dispose(); return; }
    if (mode == 0 && status == 0) { cm.dispose(); return; }
    if (mode == 1) status++; else status--;
    if (status == 0) {
        var ServerManager = Java.type('org.gms.manager.ServerManager');
        var bps = ServerManager.getApplicationContext().getBean("battlePassService");
        var pid = cm.getPlayer().getId();
        var text = "\t\t#e#d< 战令系统 >#k#n\r\n\r\n";
        try {
            var view = bps.getSeasonView(pid);
            text += "赛季：#b" + view.seasonName + "#k  等级：#r" + view.level + "#k  经验：" + view.exp + "\r\n";
            text += "付费轨道：" + (view.premium ? "#b已解锁#k" : "#r未解锁#k") + "\r\n\r\n";
            text += "#L0#查看/领取等级奖励#l\r\n";
            if (!view.premium) text += "#L1#解锁付费轨道（" + view.premiumPrice + "赞助）#l\r\n";
        } catch (e) {
            text += "当前无进行中的赛季。\r\n";
        }
        cm.sendSimple(text);
    } else if (status == 1) {
        var ServerManager = Java.type('org.gms.manager.ServerManager');
        var bps = ServerManager.getApplicationContext().getBean("battlePassService");
        if (selection == 0) cm.openNpc(9900001, 'xy/sponsor/战令奖励');
        else if (selection == 1) {
            try {
                bps.unlockPremium(cm.getPlayer().getId(), cm.getPlayer());
                cm.sendOk("付费轨道解锁成功！");
            } catch (e) {
                cm.sendOk("解锁失败：" + e);
            }
        }
        cm.dispose();
    }
}
