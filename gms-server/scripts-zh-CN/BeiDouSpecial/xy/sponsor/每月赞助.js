/*
 * 每月赞助 <每月赞助后都可以领取>：月维度周期领取（用 BossLog 月键 + 日期串实现）
 */
function start() { status = -1; action(1, 0, 0); }
function action(mode, type, selection) {
    if (mode == -1) { cm.dispose(); return; }
    if (mode == 0 && status == 0) { cm.dispose(); return; }
    if (mode == 1) status++; else status--;
    if (status == 0) {
        var monthKey = getMonthKey();
        var gotKey = "每月赞助领取_" + monthKey;
        var ServerManager = Java.type('org.gms.manager.ServerManager');
        var ss = ServerManager.getApplicationContext().getBean("sponsorService");
        var total = ss.getTotalSponsor(cm.getPlayer().getId());
        var got = getExtVal(cm, gotKey, null) > 0;
        var text = "\t\t#e#d< 每月赞助 >#k#n\r\n\r\n";
        text += "本月（" + monthKey + "）赞助达标即可领取月礼包。\r\n";
        text += "#L0#" + (got ? "#d[已领]" : (total >= 300 ? "#b[可领]" : "#r[未达标]")) + "#k 每月赞助礼包（满300赞助）#l\r\n\r\n";
        cm.sendSimple(text);
    } else if (status == 1) {
        var monthKey = getMonthKey();
        var gotKey = "每月赞助领取_" + monthKey;
        if (getExtVal(cm, gotKey, null) > 0) {
            cm.sendOk("本月已领取。"); cm.dispose(); return;
        }
        var ServerManager2 = Java.type('org.gms.manager.ServerManager');
        var ss2 = ServerManager2.getApplicationContext().getBean("sponsorService");
        if (ss2.getTotalSponsor(cm.getPlayer().getId()) < 300) {
            cm.sendOk("本月赞助未达标（需满300）。"); cm.dispose(); return;
        }
        cm.getPlayer().getCashShop().gainCash(1, 200000);
        cm.gainMeso(20000000);
        setExtVal(cm, gotKey, 1, null);
        cm.sendOk("成功领取每月赞助礼包！");
        cm.dispose();
    }
}
function getMonthKey() {
    var cal = java.util.Calendar.getInstance();
    return cal.get(java.util.Calendar.YEAR) + "-M" + (cal.get(java.util.Calendar.MONTH) + 1);
}
