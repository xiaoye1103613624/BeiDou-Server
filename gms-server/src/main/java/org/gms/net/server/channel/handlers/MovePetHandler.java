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
import org.gms.client.inventory.Pet;
import org.gms.net.packet.InPacket;
import org.gms.server.movement.AbsoluteLifeMovement;
import org.gms.server.movement.LifeMovementFragment;
import org.gms.util.PacketCreator;
import org.gms.exception.EmptyMovementException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.awt.Point;
import java.util.List;

public final class MovePetHandler extends AbstractMovementPacketHandler {
    private static final Logger log = LoggerFactory.getLogger(MovePetHandler.class);
    // 2026-12-09: 单次 MOVE_PET 允许的最大位移（容纳原生 280px 超距瞬移 + 缓冲）。
    private static final int MAX_PET_STEP = 600;
    @Override
    public final void handlePacket(InPacket p, Client c) {
        int petId = p.readInt();
        p.readLong();
//        Point startPos = StreamUtil.readShortPoint(slea);
        List<LifeMovementFragment> res;

        try {
            res = parseMovement(p);
        } catch (EmptyMovementException e) {
            return;
        }
        Character player = c.getPlayer();
        byte slot = player.getPetIndex(petId);
        if (slot == -1) {
            return;
        }
        Pet pet = player.getPet(slot);

        // 2026-12-09: MOVE_PET 权威位移校验（防隔空吸物作弊链）。
        // 原实现无条件 setPos(客户端坐标)，配合 PetLootHandler.checkPetPickupDistance
        // 用 pet.getPos() 判距离 → 作弊者可先发 MOVE_PET 把宠物瞬移到任意掉落物旁再拾取。
        // 这里取最后一个绝对坐标 fragment，与服务端权威旧位置比较：
        // 位移 > MAX_PET_STEP(600px，容纳原生 280px 瞬移 + 缓冲) 视为异常，忽略该包并回拉。
        // 正常跟随每帧位移远小于 600，零影响。
        Point oldPos = pet.getPos();
        if (oldPos != null && !res.isEmpty()) {
            LifeMovementFragment last = res.get(res.size() - 1);
            if (last instanceof AbsoluteLifeMovement) {
                Point newPos = ((AbsoluteLifeMovement) last).getPosition();
                if (newPos != null
                        && (Math.abs(newPos.x - oldPos.x) > MAX_PET_STEP
                            || Math.abs(newPos.y - oldPos.y) > MAX_PET_STEP)) {
                    log.warn("Pet move too far, drop. petId={} old={} new={} cid={}",
                            petId, oldPos, newPos, player.getId());
                    c.sendPacket(PacketCreator.enableActions());
                    return;
                }
            }
        }

        pet.updatePosition(res);
        player.getMap().broadcastMessage(player, PacketCreator.movePet(player.getId(), petId, slot, res), false);
    }
}
