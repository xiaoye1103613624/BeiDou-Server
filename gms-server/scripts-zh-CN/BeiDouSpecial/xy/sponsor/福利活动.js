/*
 * 福利活动页签：每日赞助 / 每周赞助 / 每月赞助
 */
function start() { status = -1; action(1, 0, 0); }
function action(mode, type, selection) {
    if (mode == -1) { cm.dispose(); return; }
    if (mode == 0 && status == 0) { cm.dispose(); return; }
    if (mode == 1) status++; else status--;
    if (status == 0) {
        var text = "\t\t#e#d< 福利活动 >#k#n\r\n\r\n";
        text += "\t#L1#每日赞助  #d<每日赞助后都可以领取>#k\r\n\r\n";
        text += "\t#L2#每周赞助  #d<每周赞助后都可以领取>#k\r\n\r\n";
        text += "\t#L3#每月赞助  #d<每月赞助后都可以领取>#k\r\n\r\n";
        cm.sendSimple(text);
    } else if (status == 1) {
        if (selection == 1) cm.openNpc(9900001, 'xy/sponsor/每日赞助');
        else if (selection == 2) cm.openNpc(9900001, 'xy/sponsor/每周赞助');
        else if (selection == 3) cm.openNpc(9900001, 'xy/sponsor/每月赞助');
        cm.dispose();
    }
}
