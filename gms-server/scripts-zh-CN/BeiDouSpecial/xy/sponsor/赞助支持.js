/*
 * 赞助支持 <购买卡密进行赞助>：说明三方充值途径，引导 GM/卡密兑换
 */
function start() { status = -1; action(1, 0, 0); }
function action(mode, type, selection) {
    if (mode == -1) { cm.dispose(); return; }
    if (mode == 1) status++; else status--;
    if (status == 0) {
        var text = "\t\t#e#d< 赞助支持 >#k#n\r\n\r\n";
        text += "#d赞助本服可获专属福利与称号！#k\r\n\r\n";
        text += "1. 联系GM购买卡密（三方支付：微信/支付宝）；\r\n";
        text += "2. 充值后获得卡密，请在【卡密兑换】输入领取赞助；\r\n";
        text += "3. 或由GM直接在后台发放赞助到角色；\r\n";
        text += "4. 每充值1元 = 1赞助（总赞助+可消费赞助同时增加）。\r\n\r\n";
        text += "#L1#前往卡密兑换#l\r\n";
        cm.sendSimple(text);
    } else if (status == 1) {
        if (selection == 1) cm.openNpc(9900001, 'xy/vip/CDK_兑换');
        cm.dispose();
    }
}
