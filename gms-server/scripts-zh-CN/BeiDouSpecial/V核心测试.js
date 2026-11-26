/**
 * V 核心测试数据种子（W3/W4，GM 专用，单机版）。
 * 触发：GM NPC 对话。给当前角色加一枚 400001000(绳索连接) 技能核心 + 140 碎片，
 * 通过 VCoreService.addCore / gainFragments（已接 DB）写入，走正规数据链。
 * 注意：仅用于本地测试；核心 id / 技能 id 为 192 原生五转值。
 */
var VCoreService = Java.type('org.gms.service.VCoreService');
var VCoreSkillEntry = Java.type('org.gms.client.inventory.VCoreSkillEntry');

var status;

function start() {
    status = -1;
    action(1, 0, 0);
}

function action(mode, type, selection) {
    if (status < 0) {
        var player = cm.getPlayer();
        var cid = player.getId();
        // new VCoreSkillEntry(vcoreid, level, exp, skill1, skill2, skill3, dateExpire, slot, index, lock)
        var core = new VCoreSkillEntry(400001000, 1, 0, 400001000, 0, 0, -1, 1, -1, 0);
        VCoreService.addCore(cid, core);
        VCoreService.gainFragments(cid, 140);
        cm.sendOk("【V核心测试】已给角色 cid=" + cid + " 添加核心 400001000 + 140 碎片。\n请打开 V 矩阵查看。");
        status = 1;
    } else {
        cm.dispose();
    }
}
