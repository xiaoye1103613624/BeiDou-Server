/*
 * BeiDou-Server — 野外 Boss 击杀监听：把击杀事件接入 WildBossManager。
 * Copyright (C) 2026 BeiDou-Server contributors
 * AGPL-3.0
 */
package org.gms.server.wildboss;

import org.gms.client.Character;
import org.gms.server.life.Monster;

import java.util.Map;

/**
 * 挂在每个由 WildBossManager 刷出的野外 Boss 实例上。
 *
 * <p>通过 {@code MonsterListener.monsterKilledBy}（Monster.java:967-969 调用）拿到
 * 击杀者与逐玩家伤害快照；{@code monsterKilled(int)} 保持空实现（倒计时由 manager 统一按回调计算）。
 */
public class WildBossKillListener implements org.gms.server.life.MonsterListener {

    private final WildBossManager manager;
    private final int worldId;
    private final int channelId;
    private final String defKey;

    public WildBossKillListener(WildBossManager manager, int worldId, int channelId, String defKey) {
        this.manager = manager;
        this.worldId = worldId;
        this.channelId = channelId;
        this.defKey = defKey;
    }

    @Override
    public void monsterKilled(int aniTime) {
        // 倒计时重置统一在 monsterKilledBy 里做，避免同一击杀触发两次。
    }

    @Override
    public void monsterKilledBy(Monster mob, Character killer, Map<Integer, Long> takenDamage) {
        manager.onKill(worldId, channelId, defKey, mob, killer, takenDamage);
    }

    @Override
    public void monsterDamaged(Character from, int trueDmg) {
        // 状态监控走管理端 1 分钟轮询拉取，不在伤害回调里逐次更新。
    }

    @Override
    public void monsterHealed(int trueHeal) {
        // 同上。
    }
}
