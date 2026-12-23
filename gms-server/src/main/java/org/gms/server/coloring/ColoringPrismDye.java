/*
 * ColoringPrismDye - one Coloring Prism tint record (0x11D/0x184).
 * Keyed by (characterId, tintKey); signed hue (0 none, 1..359 rotate, -(deg+1) absolute),
 * chroma/bright in [-100,100]. All zero is identity.
 */
package org.gms.server.coloring;

public record ColoringPrismDye(
        int characterId,
        int tintKey,
        int hue,
        int chroma,
        int bright)
{
    public boolean isIdentity() {
        return hue == 0 && chroma == 0 && bright == 0;
    }
}
