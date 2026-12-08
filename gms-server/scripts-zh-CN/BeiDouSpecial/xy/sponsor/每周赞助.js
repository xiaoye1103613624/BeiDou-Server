/*
 * 每周赞助 <每周赞助后都可以领取>：周维度周期领取（用 BossLog 周键 + 日期串实现）
 */
function start() { status = -1; action(1, 0, 0); }
function action(mode, type, selection) {
    if (mode == -1) { cm.dispose(); return; }
    if (mode == 0 && status == 0) { cm.dispose(); return; }
    if (mode == 1) status++; else status--;
    if (status == 0) {
        var weekKey = getWeekKey();
        var gotKey = "每周赞助领取_" + weekKey;
        var ServerManager = Java.type('org.gms.manager.ServerManager');
        var ss = ServerManager.getApplicationContext().getBean("sponsorService");
        var total = ss.getTotalSponsor(cm.getPlayer().getId());
        var got = getExtVal(cm, gotKey, false) > 0;
        var text = "\t\t#e#d< 每周赞助 >#k#n\r\n\r\n";
        text += "本周（" + weekKey + "）赞助达标即可领取周礼包。\r\n";
        text += "#L0#" + (got ? "#d[已领]" : (total >= 100 ? "#b[可领]" : "#r[未达标]")) + "#k 每周赞助礼包（满100赞助）#l\r\n\r\n";
        cm.sendSimple(text);
    } else if (status == 1) {
        var weekKey = getWeekKey();
        var gotKey = "每周赞助领取_" + weekKey;
        if (getExtVal(cm, gotKey, false) > 0) {
            cm.sendOk("本周已领取。"); cm.dispose(); return;
        }
        var ServerManager2 = Java.type('org.gms.manager.ServerManager');
        var ss2 = ServerManager2.getApplicationContext().getBean("sponsorService");
        if (ss2.getTotalSponsor(cm.getPlayer().getId()) < 100) {
            cm.sendOk("本周赞助未达标（需满100）。"); cm.dispose(); return;
        }
        cm.getPlayer().getCashShop().gainCash(1, 50000);
        cm.gainMeso(5000000);
        setExtVal(cm, gotKey, 1, false);
        cm.sendOk("成功领取每周赞助礼包！");
        cm.dispose();
    }
}
function getWeekKey() {
    var cal = java.util.Calendar.getInstance();
    return cal.get(java.util.Calendar.YEAR) + "-W" + cal.get(java.util.Calendar.WEEK_OF_YEAR);
}

/** s9 适配：扩展值替代 BossLog（daily=true 每日复位，false 每周复位） */
function getExtVal(cm, key, isDaily) {
    var v = cm.getCharacterExtendValue(key, isDaily);
    return (v == null || v == "") ? 0 : parseInt(v);
}
function setExtVal(cm, key, val, isDaily) {
    cm.saveOrUpdateCharacterExtendValue(key, String(val), isDaily);
}
