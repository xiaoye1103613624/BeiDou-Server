/*
 * 赞助相关页签：赞助支持 / 卡密兑换 / 首充奖励 / 累计赞助
 */
function start() { status = -1; action(1, 0, 0); }
function action(mode, type, selection) {
    if (mode == -1) { cm.dispose(); return; }
    if (mode == 0 && status == 0) { cm.dispose(); return; }
    if (mode == 1) status++; else status--;
    if (status == 0) {
        var text = "\t\t#e#d< 赞助相关 >#k#n\r\n\r\n";
        text += "\t#L1#赞助支持  #d<购买卡密进行赞助>#k\r\n\r\n";
        text += "\t#L2#卡密兑换  #d<输入CDK兑换点卡>#k\r\n\r\n";
        text += "\t#L3#首充奖励  #d<首次充值即可领取奖励>#k\r\n\r\n";
        text += "\t#L4#累计赞助  #d<累计赞助的奖励>#k\r\n\r\n";
        cm.sendSimple(text);
    } else if (status == 1) {
        if (selection == 1) cm.openNpc(9900001, 'xy/sponsor/赞助支持');
        else if (selection == 2) cm.openNpc(9900001, 'xy/vip/CDK_兑换');
        else if (selection == 3) cm.openNpc(9900004, '9900004_1238');
        else if (selection == 4) cm.openNpc(9900001, 'xy/sponsor/累计赞助');
        cm.dispose();
    }
}
