/*
 * 月卡菜单页签：超级月卡 / 永久金卡 / 战令系统
 */
function start() { status = -1; action(1, 0, 0); }
function action(mode, type, selection) {
    if (mode == -1) { cm.dispose(); return; }
    if (mode == 0 && status == 0) { cm.dispose(); return; }
    if (mode == 1) status++; else status--;
    if (status == 0) {
        var text = "\t\t#e#d< 月卡菜单 >#k#n\r\n\r\n";
        text += "\t#L1#超级月卡  #d<超划算，必买>#k\r\n\r\n";
        text += "\t#L2#永久金卡  #d<长期投资回报最高>#k\r\n\r\n";
        text += "\t#L3#战令系统  #d<每月必买，奖励超高>#k\r\n\r\n";
        cm.sendSimple(text);
    } else if (status == 1) {
        if (selection == 1) cm.openNpc(9900001, 'xy/sponsor/超级月卡');
        else if (selection == 2) cm.openNpc(9900001, 'xy/sponsor/永久金卡');
        else if (selection == 3) cm.openNpc(9900001, 'xy/sponsor/战令系统');
        cm.dispose();
    }
}
