package org.gms.client.command.commands.gm2;

import org.gms.client.Character;
import org.gms.client.Client;
import org.gms.client.command.Command;
import org.gms.util.I18nUtil;

/**
 * 天赋系统 GM 命令（2026-11-29）：@talent &lt;talentId&gt; &lt;level&gt;
 * 用于学习/升级天赋并验证面板属性真实生效。参数 level=0 表示清除该天赋。
 * 正式道具学习入口后续接入 SkillBookHandler 同类分支，本命令先打通管线。
 */
public class TalentCommand extends Command {
    {
        setDescription("@talent <talentId> <level> — 学习/升级天赋（0=清除）");
    }

    @Override
    public void execute(Client c, String[] params) {
        Character player = c.getPlayer();
        if (params.length < 2) {
            player.dropMessage(5, "用法: @talent <talentId> <level>  例: @talent 1 10");
            return;
        }
        try {
            int talentId = Integer.parseInt(params[0]);
            int level = Integer.parseInt(params[1]);
            if (level < 0 || level > 10) {
                player.dropMessage(5, "等级须在 0..10");
                return;
            }
            player.learnTalent(talentId, level);
            player.dropMessage(6, "天赋 " + talentId + " 设为 " + level + " 级，属性已刷新");
        } catch (NumberFormatException e) {
            player.dropMessage(5, "参数须为数字");
        }
    }
}
