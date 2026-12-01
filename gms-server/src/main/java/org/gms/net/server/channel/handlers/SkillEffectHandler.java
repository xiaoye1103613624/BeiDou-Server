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

import org.gms.client.Client;
import org.gms.client.Skill;
import org.gms.client.SkillFactory;
import org.gms.server.StatEffect;
import org.gms.constants.skills.Bishop;
import org.gms.constants.skills.Bowmaster;
import org.gms.constants.skills.Brawler;
import org.gms.constants.skills.ChiefBandit;
import org.gms.constants.skills.Corsair;
import org.gms.constants.skills.DarkKnight;
import org.gms.constants.skills.Evan;
import org.gms.constants.skills.FPArchMage;
import org.gms.constants.skills.FPMage;
import org.gms.constants.skills.Gunslinger;
import org.gms.constants.skills.Hero;
import org.gms.constants.skills.ILArchMage;
import org.gms.constants.skills.Marksman;
import org.gms.constants.skills.NightWalker;
import org.gms.constants.skills.Paladin;
import org.gms.constants.skills.ThunderBreaker;
import org.gms.constants.skills.WindArcher;
import org.gms.net.AbstractPacketHandler;
import org.gms.net.packet.InPacket;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.gms.util.PacketCreator;

public final class SkillEffectHandler extends AbstractPacketHandler {
    private static final Logger log = LoggerFactory.getLogger(SkillEffectHandler.class);

    @Override
    public void handlePacket(InPacket p, Client c) {
        int skillId = p.readInt();
        int level = p.readByte();
        byte flags = p.readByte();
        int speed = p.readByte();
        byte aids = p.readByte();//Mmmk
        switch (skillId) {
            case FPMage.EXPLOSION:
            case FPArchMage.BIG_BANG:
            case ILArchMage.BIG_BANG:
            case Bishop.BIG_BANG:
            case Bowmaster.HURRICANE:
            case Marksman.PIERCING_ARROW:
            case ChiefBandit.CHAKRA:
            case Brawler.CORKSCREW_BLOW:
            case Gunslinger.GRENADE:
            case Corsair.RAPID_FIRE:
            case WindArcher.HURRICANE:
            case NightWalker.POISON_BOMB:
            case ThunderBreaker.CORKSCREW_BLOW:
            case Paladin.MONSTER_MAGNET:
            case DarkKnight.MONSTER_MAGNET:
            case Hero.MONSTER_MAGNET:
            case Evan.FIRE_BREATH:
            case Evan.ICE_BREATH:
                c.getPlayer().getMap().broadcastMessage(c.getPlayer(), PacketCreator.skillEffect(c.getPlayer(), skillId, level, flags, speed, aids), false);
                return;
            default:
                // [VSkill] 197 PlayerHandler.java:698-712 等价路由：
                // 白名单21个老职业技能保持原逻辑零回归；VSkill（5转40000-40005 + 6转HEXA）
                // 不再丢弃，走通用释放广播 + showEffect_SkillUse + buff应用。
                // 权威依据：197 EffectPacket.java:52-54 showEffect_SkillUse、MapleSkillHandler.java:141 VSkill路由。
                if (Skill.isVSkill(skillId)) {
                    handleVSkillEffect(p, c, skillId, level, flags, speed, aids);
                    return;
                }
                log.warn("Chr {} entered SkillEffectHandler without being handled using {}", c.getPlayer(), skillId);
                return;
        }
    }

    /**
     * [VSkill] VSkill（5转/6转）释放路由，对齐 197 PlayerHandler.java:698-712 通用分支。
     * 落地内容：
     *   1) skillEffect 广播（与白名单老技能同款，客户端驱动动作/特效）；
     *   2) showEffect_SkillUse（197 EffectPacket.java:52-54，effectId=1 showSkillEffect）；
     *   3) buff 类 VSkill 走 StatEffect.applyTo 应用（197 handleSkillEffect 的通用效果应用）。
     * 边界披露：197 的召唤/叠加特例（VSkill.java:1986-2005）依赖 s9 不存在的 Summon 体系，
     *   禁臆造，不模拟召唤；冷却由 damage handler（CloseRange/Magic/Ranged :194/:80/:242）负责，避免双重冷却。
     */
    private void handleVSkillEffect(InPacket p, Client c, int skillId, int level, byte flags, int speed, byte aids) {
        var player = c.getPlayer();
        // [VSkill-6th] 上线级节点日志：VSkill 释放入口（非高频刷屏路径，每次释放一条）。
        log.info("[VSkill] 释放路由 skillId={} level={} chr={} 6转={}",
                skillId, level, player.getName(),
                org.gms.constants.HexaMatrixConstants.isSixthJobSkill(skillId));

        // 1) 通用技能效果广播（老技能同款包，零回归）
        player.getMap().broadcastMessage(player, PacketCreator.skillEffect(player, skillId, level, flags, speed, aids), false);
        // 2) showEffect_SkillUse（197 EffectOpcode.showSkillEffect=1）
        player.getMap().broadcastMessage(player,
                PacketCreator.showEffect_SkillUse(player.getId(), skillId, player.getLevel(), level, aids), false);

        // 3) buff 类 VSkill 应用：与 197 handleSkillEffect 通用分支等价
        Skill skill = SkillFactory.getSkill(skillId);
        if (skill == null) {
            log.warn("[VSkill] skillId={} 无 Skill 对象（WZ 未加载/空壳），跳过效果应用", skillId);
            return;
        }
        int effectLevel = level > 0 ? level : player.getSkillLevel(skillId);
        if (effectLevel <= 0 || effectLevel > skill.getMaxLevel()) {
            log.warn("[VSkill] skillId={} 等级异常 level={} maxLevel={}，跳过效果应用", skillId, effectLevel, skill.getMaxLevel());
            return;
        }
        StatEffect effect = skill.getEffect(effectLevel);
        if (effect != null) {
            effect.applyTo(player); // buff/被动通用应用；damage 类技能 applyTo 为 no-op 或常规处理
        }
    }
}
