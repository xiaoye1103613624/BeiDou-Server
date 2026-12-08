/*
 * BeiDou-Server — 已被 WildBossManager 接管的 AreaBoss 脚本名清单。
 * Copyright (C) 2026 BeiDou-Server contributors
 * AGPL-3.0
 */
package org.gms.server.wildboss;

import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.Set;

/**
 * 迁移到 WildBossManager 的 21 个真实野外 boss 脚本名（不含 .js 后缀）。
 *
 * <p>Channel.getEvents() 在 use_wild_boss_manager=true 时移除这些脚本的注册，
 * 防止与服务端调度双重刷怪。{@code AreaBossDoor1-6.js} 是场景机关，故意不列入，保留旧机制。
 *
 * <p>清单来源：_xy_test_temp/areaboss_list.txt（27 个脚本，其中 6 个 Door）。
 */
public final class WildBossScriptNames {

    private static final Set<String> MIGRATED = Collections.unmodifiableSet(new HashSet<>(Arrays.asList(
            "AreaBossBamboo",
            "AreaBossCentipede",
            "AreaBossDeo",
            "AreaBossDyle",
            "AreaBossEliza1",
            "AreaBossFaust1",
            "AreaBossFaust2",
            "AreaBossKimera",
            "AreaBossKingClang",
            "AreaBossKingSageCat",
            "AreaBossLeviathan",
            "AreaBossMano",
            "AreaBossNineTailedFox",
            "AreaBossSeruf",
            "AreaBossSnackBar",
            "AreaBossStumpy",
            "AreaBossTaeRoon",
            "AreaBossTimer1",
            "AreaBossTimer2",
            "AreaBossTimer3",
            "AreaBossZeno"
    )));

    /** 该事件脚本是否已迁移到 WildBossManager（应从 EventScriptManager 注销）。 */
    public static boolean isMigrated(String eventName) {
        return MIGRATED.contains(eventName);
    }

    public static int migratedCount() {
        return MIGRATED.size();
    }

    private WildBossScriptNames() {
    }
}
