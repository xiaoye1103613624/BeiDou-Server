/*
 * 赞助中心主菜单 — 四页签（商城菜单/赞助相关/福利活动/月卡菜单）
 * 复刻截图文案；所有子功能通过 cm.openNpc(9900001, 'xy/sponsor/xxx') 打开。
 * 数据统一走 sponsorService（xy_sponsor_* 表）+ battlePassService + cdkService。
 */
var 正方箭头 = "#fUI/Basic/BtHide3/mouseOver/0#";
var 皇冠 = "#fEffect/CharacterEff/1112903/0/0#";

function start() {
    status = -1;
    action(1, 0, 0);
}

function action(mode, type, selection) {
    if (mode == -1) { cm.dispose(); return; }
    if (mode == 0 && status == 0) { cm.dispose(); return; }
    if (mode == 1) status++; else status--;

    if (status == 0) {
        var text = "\t\t\t" + 皇冠 + " #d#e赞助中心#k#n " + 皇冠 + "\r\n\r\n";
        var ServerManager = Java.type('org.gms.manager.ServerManager');
        var ctx = ServerManager.getApplicationContext();
        var ss = ctx.getBean("sponsorService");
        var total = ss.getTotalSponsor(cm.getPlayer().getId());
        var spendable = ss.getSpendableSponsor(cm.getPlayer().getId());
        text += "\t累计赞助：#r" + total + "#k    可消费赞助：#b" + spendable + "#k\r\n";
        text += "\t#d充值1元=1赞助；三方充值后凭CDK兑换或联系GM发放。#k\r\n\r\n";
        text += "\t#L1#商城菜单\r\n";
        text += "\t#L2#赞助相关\r\n";
        text += "\t#L3#福利活动\r\n";
        text += "\t#L4#月卡菜单\r\n\r\n";
        cm.sendSimple(text);
    } else if (status == 1) {
        if (selection == 1) {
            cm.openNpc(9900001, 'xy/sponsor/赞助商店');
        } else if (selection == 2) {
            cm.openNpc(9900001, 'xy/sponsor/赞助相关');
        } else if (selection == 3) {
            cm.openNpc(9900001, 'xy/sponsor/福利活动');
        } else if (selection == 4) {
            cm.openNpc(9900001, 'xy/sponsor/月卡菜单');
        }
        cm.dispose();
    }
}
