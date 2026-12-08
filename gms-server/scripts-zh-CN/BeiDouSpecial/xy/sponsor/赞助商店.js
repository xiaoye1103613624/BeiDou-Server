/*
 * 商城菜单 <赞助礼包商店>：用可消费赞助购买高版本现金装备/道具
 * 奖励从 sponsorService 档位配置读取（type=item），扣 spendable_sponsor
 */
function start() { status = -1; action(1, 0, 0); }
function action(mode, type, selection) {
    if (mode == -1) { cm.dispose(); return; }
    if (mode == 0 && status == 0) { cm.dispose(); return; }
    if (mode == 1) status++; else status--;
    if (status == 0) {
        var ServerManager = Java.type('org.gms.manager.ServerManager');
        var ctx = ServerManager.getApplicationContext();
        var ss = ctx.getBean("sponsorService");
        var bal = ss.getSpendableSponsor(cm.getPlayer().getId());
        var configs = ss.listConfigs();
        var text = "\t\t#e#d< 赞助礼包商店 >#k#n\r\n";
        text += "可消费赞助：#b" + bal + "#k\r\n\r\n";
        if (configs.size() == 0) {
            text += "暂无上架商品，请联系管理员配置。\r\n";
            cm.sendOk(text); cm.dispose(); return;
        }
        for (var i = 0; i < configs.size(); i++) {
            var c = configs.get(i);
            text += "#L" + i + "##b" + c.getName() + "#k  (#d" + c.getAmount() + "赞助#k)\r\n";
        }
        cm.sendSimple(text);
    } else if (status == 1) {
        var ServerManager = Java.type('org.gms.manager.ServerManager');
        var ss = ServerManager.getApplicationContext().getBean("sponsorService");
        var configs = ss.listConfigs();
        if (selection < 0 || selection >= configs.size()) { cm.dispose(); return; }
        var c = configs.get(selection);
        // 商店：扣可消费赞助 + 发奖（可重复购买，不占用累计赞助档位限领）
        try {
            var msg = ss.purchaseWithSpendable(cm.getPlayer().getId(), c.getId(), cm.getPlayer());
            cm.sendOk("购买成功！" + (msg || ""));
        } catch (e) {
            cm.sendOk("购买失败：" + e);
        }
        cm.dispose();
    }
}
