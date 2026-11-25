/*
 * EnhStatCommand — 测试数据命令：给当前角色穿戴的装备写入 197 强化属性并即时发包。
 * 用途：绕过「改 DB 时角色已在线 → 服务端内存旧快照 → 保存时覆盖 DB」的时序问题。
 * 仅 GM4 可用，测试数据命令。
 */
package org.gms.client.command.commands.gm4;

import org.gms.client.Character;
import org.gms.client.Client;
import org.gms.client.command.Command;
import org.gms.client.inventory.Equip;
import org.gms.client.inventory.Inventory;
import org.gms.client.inventory.InventoryType;
import org.gms.util.PacketCreator;

import java.util.Collections;
import java.util.List;

public class EnhStatCommand extends Command {
    {
        setDescription("为当前穿戴装备写入强化测试数据（潜能/火花/宝珠/星之力）并即时发包");
    }

    @Override
    public void execute(Client c, String[] params) {
        final Character player = c.getPlayer();
        if (player == null) {
            return;
        }
        // 每件的测试数据：{p1,p2,p3,bp1,bp2,bp3,potState,addState,spark,soul,starForce}
        final int[][] DEMO = {
                {7, 20, 23, 24, 25, 13, 4, 17, 14, 2, 12},    // 武器
                {306, 401, 301, 24, 12, 0, 4, 20, 17, 5, 15},  // 戒指1
                {20, 23, 25, 13, 24, 0, 4, 17, 12, 5, 15},     // 戒指2
                {1, 13, 26, 11, 0, 0, 3, 0, 9, 0, 10},         // 帽子
                {306, 306, 0, 301, 0, 0, 2, 0, 12, 0, 8}       // 上衣
        };
        final Inventory equipped = player.getInventory(InventoryType.EQUIPPED);
        if (equipped == null) {
            player.yellowMessage("未找到穿戴装备。");
            return;
        }
        int applied = 0;
        for (short slot : new short[]{-11, -53, -12, -9, -8}) {
            org.gms.client.inventory.Item item = equipped.getItem(slot);
            if (!(item instanceof Equip eq)) {
                continue;
            }
            int[] d = DEMO[applied % DEMO.length];
            eq.setPotential1(d[0]); eq.setPotential2(d[1]); eq.setPotential3(d[2]);
            eq.setBonusPotential1(d[3]); eq.setBonusPotential2(d[4]); eq.setBonusPotential3(d[5]);
            eq.setPotState(d[6]); eq.setAddState(d[7]);
            eq.setSpark(d[8]); eq.setSoul(d[9]); eq.setStarForce(d[10]);
            // 火花 19 维示例值（让 tooltip 与伤害属性都有数据）
            org.gms.client.inventory.NirvanaFlame nf = new org.gms.client.inventory.NirvanaFlame();
            nf.setNstr((short) 8); nf.setNdex((short) 8); nf.setNint((short) 8); nf.setNluk((short) 8);
            nf.setNhp((short) 100); nf.setNmp((short) 100);
            nf.setNwatk((short) 6); nf.setNmatk((short) 6);
            nf.setNbossDamage((short) 3); nf.setNignorePDR((short) 3);
            eq.setNirvanaFlame(nf);
            // 即时发包：ModifyInventory(1) 覆盖原槽 + forceUpdateItem 重建客户端 Equip。
            c.sendPacket(PacketCreator.modifyInventory(true,
                    Collections.singletonList(new org.gms.client.inventory.ModifyInventory(1, eq))));
            player.forceUpdateItem(eq);
            applied++;
        }
        player.refreshCombatProfile();
        player.yellowMessage("已写入 " + applied + " 件装备的强化测试数据并即时发包。");
    }
}
