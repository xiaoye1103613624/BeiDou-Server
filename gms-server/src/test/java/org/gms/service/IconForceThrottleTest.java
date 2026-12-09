package org.gms.service;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * 图标强刷节流测试（2026-12-08）：同 key 5 分钟内仅放行一次，不同 key 独立，大小写归一。
 */
class IconForceThrottleTest {

    @Test
    void sameKeyThrottledWithinWindow() {
        IconForceThrottle t = new IconForceThrottle();
        assertTrue(t.allow("mob", 9300572), "首次 force 应放行");
        assertFalse(t.allow("mob", 9300572), "5 分钟内同 key 应拒绝");
        assertFalse(t.allow("MOB", 9300572), "大小写归一后仍应拒绝");
    }

    @Test
    void differentKeysIndependent() {
        IconForceThrottle t = new IconForceThrottle();
        assertTrue(t.allow("mob", 1));
        assertTrue(t.allow("mob", 2), "不同 id 独立");
        assertTrue(t.allow("item", 1), "不同 category 独立");
    }
}
