package org.gms.server;

import org.gms.provider.Data;
import org.gms.provider.DataProviderFactory;
import org.gms.provider.wz.WZFiles;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.Arrays;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 装备兼容性位图（2026-12-02）— 按 Angel v83 CItemInfo::RegisterEquipItemInfo@0x5CAC3D 原生移植。
 *
 * 原生三个位图不是运行时从"玩家已装备列表"构造，而是注册期从 WZ 配置构造：
 * 挂在宿主道具模板上，描述"此宿主兼容哪些目标道具"。s9 按同公式从 Character.wz 懒加载预计算。
 *
 * 公式来源（IDA 汇编级实证，docs/_equip_bitmap_forensics_v83.md）：
 * - 坐骑/鞍：鞍(191xxxx) WZ 子节点=驯服怪id(190xxxx)，bit=mobId%100。
 * - 副手：副手贴(170xxxx) WZ 子节点=武器类型号，bit=WEAPON_TABLE 1-based 序号。
 * - 宠装：宠装(180xxxx) WZ 子节点=宠物id(500xxxx)，bit=petId%1000（128位大端）。
 */
public final class EquipCompatibility {
    private static final Logger log = LoggerFactory.getLogger(EquipCompatibility.class);

    /** 武器类型表（原生 dword_BD8618..BD8658，17 项，实测 dump）。 */
    private static final int[] WEAPON_TABLE = {30, 31, 32, 33, 37, 38, 40, 41, 42, 43, 44, 45, 46, 47, 48, 49, 39};

    private static final Map<Integer, Long> MOUNT_BM = new ConcurrentHashMap<>();
    private static final Map<Integer, Integer> STICK_BM = new ConcurrentHashMap<>();
    private static final Map<Integer, byte[]> PET_BM = new ConcurrentHashMap<>();
    private static final byte[] EMPTY_PET = new byte[16];

    private EquipCompatibility() {}

    /** 武器类型号 → 1-based bit index（对齐 sub_46D3DB@0x46d3db），不在表→0。 */
    private static int weaponBitIndex(int weaponType) {
        for (int i = 0; i < WEAPON_TABLE.length; i++)
            if (WEAPON_TABLE[i] == weaponType)
                return i + 1;
        return 0;
    }

    /** 道具id → 武器类型号（对齐 get_weapon_type@0x460AA0），非武器→0。 */
    private static int getWeaponType(int id) {
        if (id / 1000000 != 1) return 0;
        int t = id / 10000 % 100;
        if ((t >= 30 && t <= 33) || t == 37 || t == 38 || (t >= 40 && t <= 49))
            return t;
        return 0;
    }

    private static String imgName(int itemId) {
        return String.format("%08d", itemId); // 1912000 -> 01912000.img
    }

    /** 读 WZ 道具节点的子节点名（兼容目标id列表）并建位图。懒加载+缓存。 */
    private static long mountBitmap(int saddleId) {
        return MOUNT_BM.computeIfAbsent(saddleId, id -> {
            long bm = 0;
            try {
                Data rootTamingMob = DataProviderFactory.getDataProvider(WZFiles.CHARACTER).getData("TamingMob");
                Data node = (rootTamingMob != null) ? rootTamingMob.getChildByPath(imgName(id) + ".img") : null;
                if (node != null) {
                    for (Data child : node.getChildren()) {
                        int mobId = parseId(child.getName());
                        if (mobId / 10000 == 190) // 驯服怪 190xxxx
                            bm |= 1L << (mobId % 100);
                    }
                }
            } catch (Exception e) {
                log.warn("[EquipCompat] 坐骑位图构建失败 saddle={}: {}", id, e.toString());
            }
            return bm;
        });
    }

    private static int stickBitmap(int stickerId) {
        return STICK_BM.computeIfAbsent(stickerId, id -> {
            int bm = 0;
            try {
                Data weaponRoot = DataProviderFactory.getDataProvider(WZFiles.CHARACTER).getData("Weapon");
                Data node = (weaponRoot != null) ? weaponRoot.getChildByPath(imgName(id) + ".img") : null;
                if (node != null) {
                    for (Data child : node.getChildren()) {
                        int wt = parseId(child.getName());
                        int bit = weaponBitIndex(wt);
                        if (bit > 0)
                            bm |= 1 << bit;
                    }
                }
            } catch (Exception e) {
                log.warn("[EquipCompat] 副手位图构建失败 sticker={}: {}", id, e.toString());
            }
            return bm;
        });
    }

    private static byte[] petBitmap(int petEquipId) {
        return PET_BM.computeIfAbsent(petEquipId, id -> {
            byte[] bm = new byte[16]; // 128-bit
            try {
                Data rootPetEquip = DataProviderFactory.getDataProvider(WZFiles.CHARACTER).getData("PetEquip");
                Data node = (rootPetEquip != null) ? rootPetEquip.getChildByPath(imgName(id) + ".img") : null;
                if (node != null) {
                    for (Data child : node.getChildren()) {
                        int petId = parseId(child.getName());
                        if (petId / 10000 == 500) // 宠物 500xxxx
                            setBit128(bm, petId % 1000);
                    }
                }
            } catch (Exception e) {
                log.warn("[EquipCompat] 宠装位图构建失败 petEquip={}: {}", id, e.toString());
            }
            return bm;
        });
    }

    private static int parseId(String s) {
        try { return Integer.parseInt(s); } catch (Exception e) { return 0; }
    }

    /** UINT128::setBitNumber@0x873AD5：大端位序 words[idx>>5] |= 1<<(31-(idx&31))。 */
    private static void setBit128(byte[] bm, int idx) {
        int word = idx >> 5;
        if (word < 0 || word >= bm.length) return;
        int bit = 31 - (idx & 31);
        bm[word] |= (byte) (1 << bit);
    }

    private static boolean getBit128(byte[] bm, int idx) {
        int word = idx >> 5;
        if (word < 0 || word >= bm.length) return false;
        return ((bm[word] >> (31 - (idx & 31))) & 1) != 0;
    }

    // ==================== 运行时判定（供 canWearEquipment 调用） ====================

    /** 坐骑/鞍兼容（对齐 IsItemSuitedForTamingMob@0x4b1113）：宿主鞍191xxxx + 待穿驯服怪190xxxx + 位图命中。 */
    public static boolean isSaddleCompatible(int saddleId, int candidateTamedMobId) {
        if (saddleId / 10000 != 191 || candidateTamedMobId / 10000 != 190) return false;
        return ((mountBitmap(saddleId) >> (candidateTamedMobId % 100)) & 1L) != 0;
    }

    /** 副手/武器兼容（对齐 IsAbleToStickWithWeapon@0x46d39c）：宿主副手170xxxx + 待验证武器1xxxxxx + 位图命中。 */
    public static boolean isStickCompatible(int stickerId, int candidateWeaponId) {
        if (stickerId / 100000 != 17) return false;
        int wt = getWeaponType(candidateWeaponId);
        int bit = weaponBitIndex(wt);
        if (bit == 0) return false;
        return ((stickBitmap(stickerId) >> bit) & 1) != 0;
    }

    /** 宠装/宠物兼容（对齐 IsItemSuitedForPet@0x46d408）：宿主宠装180xxxx + 待穿宠物500xxxx + 128位图命中。 */
    public static boolean isPetEquipCompatible(int petEquipId, int candidatePetId) {
        if (petEquipId / 10000 != 180 || candidatePetId / 10000 != 500) return false;
        return getBit128(petBitmap(petEquipId), candidatePetId % 1000);
    }

    /** 调试/诊断：清空缓存（WZ 热更新场景）。 */
    public static void clearCache() {
        MOUNT_BM.clear(); STICK_BM.clear(); PET_BM.clear();
    }
}
