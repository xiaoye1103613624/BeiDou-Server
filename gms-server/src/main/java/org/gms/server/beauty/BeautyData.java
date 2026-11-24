package org.gms.server.beauty;

/** 美容院造型槽数据（Hair/Face/Skin 三 tab 共用记录）。 */
public record BeautyData(int characterId, int slot, int type, int gender, int skin, int hair, int face,
                         int hat, int top, int bottom, int shoes, int weapon, int cashWeapon) {
}
