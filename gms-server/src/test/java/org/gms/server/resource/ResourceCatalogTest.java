package org.gms.server.resource;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/**
 * 统一资源管理：共用资源按「规范类型 + id」单份存储的核心不变量测试。
 */
class ResourceCatalogTest {

    @Test
    void allItemSubTypesCollapseToOneCanonicalType() {
        // 装备、消耗、现金、坐骑等业务/目录叫法，全部折叠成同一个 item 类型——
        // 保证同一道具 id 在怪物爆物/NPC 商店/抽奖/装备栏只对应同一份图片。
        for (String alias : List.of("item", "cash", "consume", "eqp", "etc", "ins",
                "pet", "equip", "character", "Data/Character", "Data/Item/Cash", "MOB")) {
            assertNotNull(ResourceCatalog.canonicalize(alias));
        }
        assertEquals("item", ResourceCatalog.canonicalize("equip"));
        assertEquals("item", ResourceCatalog.canonicalize("cash"));
        assertEquals("item", ResourceCatalog.canonicalize("Data/Character"));
        assertEquals("mob", ResourceCatalog.canonicalize("monster"));
        assertEquals("mob", ResourceCatalog.canonicalize("Data/Mob"));
        assertEquals("skill", ResourceCatalog.canonicalize("skills"));
        assertEquals("npc", ResourceCatalog.canonicalize("npcs"));
    }

    @Test
    void describeExposesSharedBusinessRefs() {
        ResourceCatalog item = ResourceCatalog.byId("item");
        assertNotNull(item);
        assertTrue(item.businesses().contains("drop"));
        assertTrue(item.businesses().contains("gachapon"));
        assertTrue(item.businesses().contains("npcshop"));
        assertTrue(item.clientDirs().contains("Data/Character"));
    }

    @Test
    void businessViewGroupsByCanonicalTypeNotByBusiness() {
        List<Map<String, Object>> rows = ResourceCatalog.listView("business");
        assertEquals(ResourceCatalog.values().length, rows.size());
        // 一个规范类型一行，业务只是这一行的标签——不按业务拆成多份存储键。
        Map<String, Object> itemRow = rows.stream()
                .filter(r -> "item".equals(r.get("id")))
                .findFirst().orElseThrow();
        assertTrue(String.valueOf(itemRow.get("label")).contains("drop"));
    }

    @Test
    void unknownFallsBackToItemAndIsCaseInsensitive() {
        assertEquals("item", ResourceCatalog.canonicalize(null));
        assertEquals("item", ResourceCatalog.canonicalize("  "));
        assertEquals("weird", ResourceCatalog.canonicalize("Weird"));
    }
}
