package org.gms.server.wildboss;

import org.gms.server.wildboss.WildBossDefinitions.Def;
import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

/**
 * 2026-12-07 野外 Boss 管理：定义表与迁移脚本清单的一致性回归测试。
 * 纯逻辑，不需要 Spring 上下文 / DB。
 */
class WildBossDefinitionsTest {

    @Test
    void defKeysAreUniqueAndPositive() {
        List<Def> all = WildBossDefinitions.all();
        assertTrue(all.size() >= 21, "至少覆盖 21 个迁移的野外 boss");
        Set<String> keys = new HashSet<>();
        for (Def d : all) {
            assertTrue(keys.add(d.defKey()), "defKey 重复: " + d.defKey());
            assertTrue(d.baseIntervalSec() > 0, "间隔必须为正: " + d.defKey());
            assertTrue(d.mobId() > 0 && d.mapId() > 0, "mobId/mapId 必须为正: " + d.defKey());
            assertNotNull(d.announceI18nKey(), "公告 i18n key 不能为空: " + d.defKey());
        }
    }

    @Test
    void pianusLeftAndRightAreIndependent() {
        Def left = WildBossDefinitions.get("PIANUS_LEFT");
        Def right = WildBossDefinitions.get("PIANUS_RIGHT");
        assertNotNull(left);
        assertNotNull(right);
        assertEquals(8510000, left.mobId());
        assertEquals(8520000, right.mobId());
        assertEquals(230040420, left.mapId());
        assertEquals(230040420, right.mapId());
        // 左右基准间隔不同（24h / 36h），共享倍率也不会拉平
        assertEquals(86400, left.baseIntervalSec());
        assertEquals(129600, right.baseIntervalSec());
        assertNotEquals(left.baseIntervalSec(), right.baseIntervalSec());
        // 固定点：左右两个坐标
        assertEquals(WildBossDefinitions.SpawnStrategy.FIXED, left.spawnStrategy());
        assertEquals(568, left.spawnX());
        assertEquals(-459, right.spawnX());
    }

    @Test
    void migratedScriptCountMatchesDefinitions() {
        // 21 个真实 boss 脚本（areaboss_list.txt：27 个脚本 - 6 个 Door）
        assertEquals(21, WildBossScriptNames.migratedCount());
        assertTrue(WildBossScriptNames.isMigrated("AreaBossLeviathan"));
        assertTrue(WildBossScriptNames.isMigrated("AreaBossMano"));
        // Door 是场景机关，保留旧机制，不在迁移清单
        assertFalse(WildBossScriptNames.isMigrated("AreaBossDoor1"));
        assertFalse(WildBossScriptNames.isMigrated("AreaBossDoor6"));
    }

    @Test
    void intervalsUseNostalgicGuideNotThreeHours() {
        // 2026-12-07 用户纠正：脚本 boss 间隔不能用统一 3 小时，按怀旧小册子真实间隔
        assertEquals(2700, WildBossDefinitions.get("MANO").baseIntervalSec(), "红蜗牛王=45min");
        assertEquals(2700, WildBossDefinitions.get("STUMPY").baseIntervalSec(), "树妖王=45min");
        assertEquals(14400, WildBossDefinitions.get("JR_BALROG").baseIntervalSec(), "蝙蝠怪=4h");
        assertEquals(86400, WildBossDefinitions.get("PIANUS_LEFT").baseIntervalSec(), "鱼王左=24h");
        assertEquals(129600, WildBossDefinitions.get("PIANUS_RIGHT").baseIntervalSec(), "鱼王右=36h");
        assertEquals(82800, WildBossDefinitions.get("BLUE_MUSHMOM").baseIntervalSec(), "蓝蘑菇王=23h");
        assertEquals(1800, WildBossDefinitions.get("MUSHMOM").baseIntervalSec(), "蘑菇王=30min");
    }

    @Test
    void intervalOverrideChangesEffectiveBaseButKeepsOriginal() {
        Def d = WildBossDefinitions.get("MANO");
        int original = d.baseIntervalSec();
        assertEquals(0, d.getIntervalOverrideSec());
        d.setIntervalOverrideSec(600);
        assertEquals(600, d.getIntervalOverrideSec());
        assertEquals(original, d.baseIntervalSec(), "override 不改基准常量");
        d.setIntervalOverrideSec(0); // 复位，避免影响其它测试
    }
}
