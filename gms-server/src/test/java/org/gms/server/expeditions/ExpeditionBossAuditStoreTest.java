package org.gms.server.expeditions;

import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

/**
 * 2026-12-07 远征 Boss 审计：个人伤害明细 JSON 构建回归测试（纯逻辑，无需 DB/Spring）。
 */
class ExpeditionBossAuditStoreTest {

    @Test
    void buildDamageDetailJsonIncludesMvpAndPartyFlags() {
        Map<Integer, Long> damage = new HashMap<>();
        damage.put(1001, 5000L);
        damage.put(1002, 3000L);
        Map<Integer, String> names = new HashMap<>();
        names.put(1001, "战士A");
        names.put(1002, "法师B");
        Set<Integer> party = new HashSet<>();
        party.add(1001);

        String json = ExpeditionBossAuditStore.buildDamageDetailJson(damage, names, 1001, party, 8000L);

        assertTrue(json.startsWith("[") && json.endsWith("]"));
        assertTrue(json.contains("\"cid\":1001"));
        assertTrue(json.contains("\"name\":\"战士A\""));
        assertTrue(json.contains("\"damage\":5000"));
        assertTrue(json.contains("\"ratio\":62.50"), "5000/8000=62.50%");
        assertTrue(json.contains("\"ratio\":37.50"), "3000/8000=37.50%");
        assertTrue(json.contains("\"isMvp\":true"));
        assertTrue(json.contains("\"inParty\":true"));
        assertTrue(json.contains("\"isMvp\":false"));
        assertTrue(json.contains("\"inParty\":false"));
    }

    @Test
    void escapeQuotesAndBackslashesInName() {
        Map<Integer, Long> damage = new HashMap<>();
        damage.put(1, 10L);
        Map<Integer, String> names = new HashMap<>();
        names.put(1, "a\"b\\c");
        String json = ExpeditionBossAuditStore.buildDamageDetailJson(damage, names, 1, Set.of(1), 10L);
        assertTrue(json.contains("a\\\"b\\\\c"), "特殊字符须转义，避免破坏 JSON");
    }
}
