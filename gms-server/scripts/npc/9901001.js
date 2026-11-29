/*
 * 9901001.js — 武器级突破上限测试 NPC（方案 C，2026-11-25）
 * 用服务端脚本接口设置主武器突破值（不直接改 DB），验证：
 *   1) 装备 tooltip 显示「突破上限武器 / 突破上限 +N / 可突破次数 M」
 *   2) 0x3730 下发值 = 角色破功值 + 武器突破汇总，客户端标题/伤害 clamp 同步刷新
 * 触发：任意地图摆一个 NPC 9901001，或在现有测试 NPC 上调用本脚本。
 * 说明：这是测试/调试入口，正式投放可删除或加 GM 门槛。
 */
var status = 0;

function start() {
    status = -1;
    action(1, 0, 0);
}

function action(mode, type, selection) {
    if (mode < 0) { cm.dispose(); return; }
    status++;
    if (status == 0) {
        var cap = cm.getEffectiveDamageCap();
        var lb = cm.getEquipLimitBreak(-11);
        var ap = cm.getEquipAddLimitPoint(-11);
        cm.sendSimple("#b[武器突破上限测试]#k\r\n"
            + "当前生效伤害上限（0x3730）：#r" + cap + "#k\r\n"
            + "主武器突破卷累计：" + lb + "  极限突破石加成：" + ap + "\r\n"
            + "#L0#突破卷 +10000（主武器 -11）#l\r\n"
            + "#L1#极限突破石 +50000（一次性）#l\r\n"
            + "#L2#清除武器突破值#l\r\n"
            + "#L3#仅查询，不修改#l");
    } else if (status == 1) {
        if (selection == 0) {
            cm.setEquipLimitBreak(-11, cm.getEquipLimitBreak(-11) + 10000);
            cm.message("已给主武器 +10000 突破卷累计，注意 tooltip 与标题刷新。");
        } else if (selection == 1) {
            cm.setEquipAddLimitPoint(-11, cm.getEquipAddLimitPoint(-11) + 50000);
            cm.message("已给主武器 +50000 极限突破石加成（一次性）。");
        } else if (selection == 2) {
            cm.setEquipLimitBreak(-11, 0);
            cm.setEquipAddLimitPoint(-11, 0);
            cm.message("已清除主武器突破值。");
        } else {
            cm.message("当前生效上限：" + cm.getEffectiveDamageCap());
        }
        cm.dispose();
    }
}
