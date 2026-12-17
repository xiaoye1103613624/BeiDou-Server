/*
	This file is part of the OdinMS Maple Story Server
    Copyright (C) 2008 Patrick Huy <patrick.huy@frz.cc>
		       Matthias Butz <matze@odinms.de>
		       Jan Christian Meyer <vimes@odinms.de>

    This program is free software: you can redistribute it and/or modify
    it under the terms of the GNU Affero General Public License as
    published by the Free Software Foundation version 3 as published by
    the Free Software Foundation. You may not use, modify or distribute
    this program under any other version of the GNU Affero General Public
    License.

    This program is distributed in the hope that it will be useful,
    but WITHOUT ANY WARRANTY; without even the implied warranty of
    MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
    GNU Affero General Public License for more details.

    You should have received a copy of the GNU Affero General Public License
    along with this program.  If not, see <http://www.gnu.org/licenses/>.
*/
package org.gms.net.server.channel.handlers;

import org.gms.client.Character;
import org.gms.client.Client;
import org.gms.client.autoban.AutobanFactory;
import org.gms.client.inventory.Pet;
import org.gms.net.AbstractPacketHandler;
import org.gms.net.packet.InPacket;
import org.gms.server.maps.MapItem;
import org.gms.server.maps.MapObject;
import org.gms.util.PacketCreator;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.awt.*;
import java.util.Set;

/**
 * @author TheRamon
 * @author Ronan
 */
public final class PetLootHandler extends AbstractPacketHandler {
    private static final Logger log = LoggerFactory.getLogger(PetLootHandler.class);

    @Override
    public final void handlePacket(InPacket p, Client c) {
        Character chr = c.getPlayer();

        byte petIndex = chr.getPetIndex(p.readInt());
        Pet pet = chr.getPet(petIndex);
        if (pet == null || !pet.isSummoned()) {
            c.sendPacket(PacketCreator.enableActions());
            return;
        }

        p.skip(13);
        int oid = p.readInt();
        MapObject ob = chr.getMap().getMapObject(oid);
        try {
            MapItem mapitem = (MapItem) ob;
            if (mapitem.getMeso() > 0) {
                if (!chr.isEquippedMesoMagnet(petIndex)) {
                    c.sendPacket(PacketCreator.enableActions());
                    return;
                }

                if (chr.isEquippedPetItemIgnore(petIndex)) {
                    final Set<Integer> petIgnore = chr.getExcludedItems();
                    if (!petIgnore.isEmpty() && petIgnore.contains(Integer.MAX_VALUE)) {
                        c.sendPacket(PacketCreator.enableActions());
                        return;
                    }
                }
            } else {
                if (!chr.isEquippedItemPouch(petIndex)) {
                    c.sendPacket(PacketCreator.enableActions());
                    return;
                }

                if (chr.isEquippedPetItemIgnore(petIndex)) {
                    final Set<Integer> petIgnore = chr.getExcludedItems();
                    if (!petIgnore.isEmpty() && petIgnore.contains(mapitem.getItem().getItemId())) {
                        c.sendPacket(PacketCreator.enableActions());
                        return;
                    }
                }
            }

            // 距离反作弊：检测宠物是否真实在物品附近
            if (!checkPetPickupDistance(chr, pet, ob)) {
                c.sendPacket(PacketCreator.enableActions());
                return;
            }

            chr.pickupItem(ob, petIndex);
        } catch (NullPointerException | ClassCastException e) {
            c.sendPacket(PacketCreator.enableActions());
        }
    }

    /**
     * 检测宠物位置与物品位置的距离，防止全图吸物作弊。
     * 2026-12-13：只以宠物位置为判据（移除旧的"玩家在场即无条件放行"绕过口）；
     * 传送门后宠物滞后时用传送前坐标补偿一次。宠物刚召唤(位置未初始化)时跳过检测。
     *
     * @return true=距离合法，false=距离异常已拦截
     */
    private boolean checkPetPickupDistance(Character chr, Pet pet, MapObject ob) {
        Point itemPos = ob.getPosition();

        // 2026-12-13 反作弊收紧：删除旧「玩家本人就在物品 800x600 内即无条件放行」
        // 的短路——该分支让 MOVE_PET 位移(600px 限幅)失去意义：作弊者把宠物瞬移到
        // 物品旁、自己站远处在 800x600 外也不判宠物距离，即可隔空吸物。
        // 新口径：拾取距离只以【宠物位置】为准；宠物未初始化(0,0)仍放行兼容刚召唤。
        // 传送门合法场景：宠物跟随瞬移后位置可能滞后，用传送前坐标补偿一次
        // （1.5s 有效期，见 Character.getPetLootTeleportBeforePos），但补偿点仍须在物品附近。
        Point petPos = pet.getPos();
        // 宠物刚召唤尚未移动时 pos 为 (0,0)，跳过检测
        if (petPos.x == 0 && petPos.y == 0) {
            return true;
        }

        // 传送补偿：玩家最近用过内传送门时，拾取参照点可取传送前玩家坐标
        // （等价于"宠物本应跟随到那里"），避免传送后捡旧掉落被误判为真空。
        Point beforePos = chr.getPetLootTeleportBeforePos();
        Point refPos = petPos;
        if (beforePos != null
                && Math.abs(petPos.x - chr.getPosition().x) > 800) {
            // 宠物明显滞后于传送后的玩家，才启用补偿点
            refPos = beforePos;
        }

        int diffX = Math.abs(refPos.x - itemPos.x);
        int diffY = Math.abs(refPos.y - itemPos.y);

        // 全图真空：远超正常拾取范围，直接判定为作弊
        if (diffX > 800 || diffY > 600) {
            AutobanFactory.PET_ITEM_VAC.addPoint(chr.getAutoBanManager(),
                    "宠物" + pet.getName() + "地图ID：" + chr.getMapId() + "距离物品: " + diffX + " " + diffY);
            log.warn("宠物{}地图ID：{}距离物品: {} {}", pet.getName(), chr.getMapId(), diffX, diffY);
            return false;
        }

        // 短距真空：距离略超正常范围，但未到全图级别
        if (diffX > 400 || diffY > 400) {
            AutobanFactory.PET_SHORT_ITEM_VAC.addPoint(chr.getAutoBanManager(),
                    "宠物" + pet.getName() + "地图ID：" + chr.getMapId() + "距离物品: " + diffX + " " + diffY);
            log.warn("宠物{}地图ID：{}距离物品: {} {}", pet.getName(), chr.getMapId(), diffX, diffY);
            return false;
        }

        return true;
    }
}
