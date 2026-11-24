/*
 * TintStore — in-memory ColorPrism tint state (native port 2026-11-18).
 *
 * Design decision: the operator chose "SQL on disk, executed manually". The reference build stores
 * tints in 18 DB columns on characters/inventoryequipment/inventoryitems, but touching those columns
 * before the DDL runs would make Character load throw and break login. So ALL tint state lives here,
 * keyed by (characterId, tintKey). tintKey space matches the reference wire contract:
 *   - equip itemId (1xxxxxx), +10000000 for its effect layer
 *   - TINT_KEY_HAIR=1 / FACE=2 / SKIN=3
 *   - skillId + 30000000
 * When the operator applies db/extensions/coloring-prism-standalone.sql and wants persistence, a
 * future pass can hydrate this store from that table without changing the wire protocol.
 */
package org.gms.server;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

public final class TintStore {
    public static final int TINT_KEY_HAIR = 1;
    public static final int TINT_KEY_FACE = 2;
    public static final int TINT_KEY_SKIN = 3;
    public static final int TINT_KEY_EFFECT_BIAS = 10000000;
    public static final int TINT_KEY_SKILL_BIAS = 30000000;

    public record Tint(int hue, int chroma, int bright) {
        public boolean isIdentity() { return hue == 0 && chroma == 0 && bright == 0; }
    }

    private static final TintStore INSTANCE = new TintStore();
    // characterId -> (tintKey -> tint)
    private final Map<Integer, Map<Integer, Tint>> byChar = new ConcurrentHashMap<>();

    public static TintStore get() { return INSTANCE; }
    private TintStore() {}

    public void set(int charId, int key, int hue, int chroma, int bright) {
        byChar.computeIfAbsent(charId, k -> new ConcurrentHashMap<>())
               .put(key, new Tint(hue, chroma, bright));
    }

    public void clear(int charId, int key) {
        Map<Integer, Tint> m = byChar.get(charId);
        if (m != null) m.remove(key);
    }

    public Tint get(int charId, int key) {
        Map<Integer, Tint> m = byChar.get(charId);
        return m == null ? null : m.get(key);
    }

    public boolean has(int charId, int key) {
        Tint t = get(charId, key);
        return t != null && !t.isIdentity();
    }

    /** All non-identity tints of a character, for the SNAPSHOT packet. */
    public Map<Integer, Tint> snapshot(int charId) {
        Map<Integer, Tint> m = byChar.get(charId);
        if (m == null) return Map.of();
        Map<Integer, Tint> out = new ConcurrentHashMap<>();
        for (Map.Entry<Integer, Tint> e : m.entrySet())
            if (!e.getValue().isIdentity()) out.put(e.getKey(), e.getValue());
        return out;
    }
}
