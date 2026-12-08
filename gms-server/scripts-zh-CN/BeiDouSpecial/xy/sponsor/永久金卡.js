/*
 * 永久金卡 <长期投资回报最高>：一次性高阶赞助办永久权益（哨兵值 -1 表示永久）
 */
var GOLD_KEY = "permanent_goldcard";
function start() { status = -1; action(1, 0, 0); }
function action(mode, type, selection) {
    if (mode == -1) { cm.dispose(); return; }
    if (mode == 0 && status == 0) { cm.dispose(); return; }
    if (mode == 1) status++; else status--;
    if (status == 0) {
        var v = cm.getPlayer().getCharacterExtendValue(GOLD_KEY);
        var isGold = (v == "1" || v == "-1");
        var text = "\t\t#e#d< 永久金卡 >#k#n\r\n\r\n";
        text += "#r长期投资回报最高！#k 永久金卡享专属称号、每日福利与金卡标识。\r\n\r\n";
        text += "当前状态：" + (isGold ? "#b已开通（永久）#k" : "#r未开通#k") + "\r\n\r\n";
        if (!isGold) text += "#L0#办理永久金卡（1888可消费赞助，永久有效）#l\r\n";
        if (isGold) text += "#L1#领取今日金卡福利#l\r\n";
        cm.sendSimple(text);
    } else if (status == 1) {
        var v = cm.getPlayer().getCharacterExtendValue(GOLD_KEY);
        if (selection == 0) {
            if (v == "1" || v == "-1") { cm.sendOk("已开通永久金卡。"); cm.dispose(); return; }
            var ServerManager = Java.type('org.gms.manager.ServerManager');
            var ss = ServerManager.getApplicationContext().getBean("sponsorService");
            if (ss.getSpendableSponsor(cm.getPlayer().getId()) < 1888) {
                cm.sendOk("可消费赞助不足1888。"); cm.dispose(); return;
            }
            ss.spend(cm.getPlayer().getId(), 1888);
            cm.getPlayer().saveOrUpdateCharacterExtendValue(GOLD_KEY, "-1");
            cm.gainItem(1142173, 1); // 专属称号示例
            cm.sendOk("恭喜开通永久金卡！永久有效，每日可领金卡福利。");
        } else if (selection == 1) {
            if (getExtVal(cm, "永久金卡福利", true) > 0) {
                cm.sendOk("今日福利已领取。"); cm.dispose(); return;
            }
            cm.getPlayer().getCashShop().gainCash(1, 30000);
            cm.gainMeso(5000000);
            setExtVal(cm, "永久金卡福利", 1, true);
            cm.sendOk("领取今日金卡福利成功！");
        }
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
