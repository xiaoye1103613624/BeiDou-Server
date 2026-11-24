package org.gms.constants.inventory;

/**
 * 装备槽位编号表（2026-11-12 装备槽位扩展）。
 * <p>
 * 权威口径：{@code E:\project\BeiDou-Server_S10\...\EquipSlot.java} 与
 * {@code docs/features/equip-slot-expansion-2026-11/official-slot-mapping.md}。
 * <p>
 * 装备 ID 号段（100/115/116/119/…）与这里的负数槽位是 <b>两套编号</b>，
 * 由 {@code ItemInformationProvider#getEquipmentSlot} 的 prefix override 映射，
 * 不是「开头一致」。客户端 EquipSlot::wire_bodypart() 与本协议逐项对齐。
 * <p>
 * 本 fork 的客户端是源码级重实现（E:\project\MapleStory-Client），
 * 会自行遍历 EQUIPPED 累加属性，故 <b>不移植</b> S10 的
 * ExtendedEquipRegistry sidecar / clientBlind / STAT_CHANGED 注入机制。
 *
 * @author The Spookster (The Real Spookster)
 */
public enum EquipSlot {

    HAT("Cp", -1),
    SPECIAL_HAT("HrCp", -1),
    FACE_ACCESSORY("Af", -2),
    EYE_ACCESSORY("Ay", -3),
    EARRINGS("Ae", -4),
    TOP("Ma", -5),
    OVERALL("MaPn", -5),
    PANTS("Pn", -6),
    SHOES("So", -7),
    GLOVES("GlGw", -8),
    CASH_GLOVES("Gv", -8),
    CAPE("Sr", -9, -109),
    SHIELD("Si", -10),                 // 109 盾牌 only（既有 index 9，不动）
    WEAPON("Wp", -11),
    WEAPON_2("WpSi", -11),
    LOW_WEAPON("WpSp", -11),

    // 六戒：原生 −12/−13/−15/−16 + sidecar −52/−53（S10 EquipSlot.RING；
    // 国服 CMS079 六戒社区映射同值；客户端 RING5/6 主栏右上 (104,32)/(137,32)）。
    // cash 镜像 −152/−153 与 S10 对齐。
    RING("Ri", -12, -13, -15, -16, -52, -53, -152, -153),
    // 第二项链 -51（v083 原生 BP51；锁定不改号）
    PENDANT("Pe", -17, -51),

    TAMED_MOB("Tm", -18),
    SADDLE("Sd", -19),
    SHOULDER("Sh", -20),              // 护肩 115xxxx；勿用 Sd/-8（与手套冲突）
    // 口袋 −33 only（角色）；−133 仍属宠装拾取袋 → PET_BODY_PARTS / isPetEquipStorageSlot。
    // 客户端 PetBodyPart 已剔除 BP33，from_wire 不把 133 归一成 33。
    POCKET("Po", -33),
    MEDAL("Me", -49),
    BELT("Be", -50),

    // 徽章/图腾/纹章/心脏：UI 已分流（主栏 / totem 三格 / Android）；wire 不变。
    // TOTEM4(-58) 仍允许存量卸下；客户端 find_equipslot 不再选 −58 作新穿。
    BADGE("Ba", -54, -154),
    TOTEM("To", -55, -56, -57, -58, -155, -156, -157, -158),
    EMBLEM("Em", -59, -159),          // 纹章 119xxxx
    // 机器人：192 原生 CAndroidTab / UIWindow4 Equip/Android = BP 1200–1206。
    // 旧 Addon BP60/-160 仅兼容存量；新穿戴以 -1200 段为准（客户端 ANDROID1）。
    ANDROID("Dr", -1200, -1201, -1202, -1203, -1204, -1205, -1206,
            -1300, -1301, -1302, -1303, -1304, -1305, -1306,
            -60, -160),
    HEART("Ht", -61, -161),           // 心脏 167xxxx
    // 神秘徽章栏 6 格（客户端 UIMysticBadge；sidecar BP70–75）
    MYSTIC("Mb", -70, -71, -72, -73, -74, -75, -170, -171, -172, -173, -174, -175),

    PET_EQUIP;

    /**
     * v083 原版 {@code is_correct_bodypart} 的宠物座位（BP14/21..48）。
     * 现金/普通镜像都归一化到 BP 后比对，防止「帽子时装装备到宠物」。
     */
    // BP33 已划给角色口袋 POCKET(−33)；cash −133（2 号宠拾取袋）在 isPetEquipStorageSlot 特判。
    private static final int[] PET_BODY_PARTS = {
            14,
            21, 22, 23, 24, 25, 26, 27, 28, 29,
            30, 31, 32, 34, 35, 36, 37, 38,
            39, 40, 41, 42, 43, 44, 45, 46, 47, 48
    };

    private String name;
    private int[] allowed;

    EquipSlot() {
    }

    EquipSlot(String wz, int... in) {
        name = wz;
        allowed = in;
    }

    public String getName() {
        return name;
    }

    /** True if equipped inventory position is a pet-equip storage seat. */
    public static boolean isPetEquipStorageSlot(int slot) {
        if (slot >= 0) {
            return false;
        }
        int bp = -slot;
        // 133 = cash 2 号宠拾取袋（S10）；勿归一成角色口袋 BP33。
        if (bp == 133) {
            return true;
        }
        if (bp >= 100 && bp <= 199) {
            bp -= 100;
        }
        for (int petBp : PET_BODY_PARTS) {
            if (petBp == bp) {
                return true;
            }
        }
        return false;
    }

    /**
     * 穿戴校验（唯一入口 ItemInformationProvider#canWearEquipment）。
     * <p>
     * 精确匹配 allowed[]；cash 镜像只在 allowed[] 未显式列出对应镜像位时
     * 由 {@code allow - 100} 推出。<b>禁止</b>恢复
     * {@code return cash && slot < 0} 的 catch-all —— 它会让帽子时装落到
     * 宠物座位（-121/-122/…），S10 已因该漏洞出过「帽子装备到宠物」事故。
     */
    public boolean isAllowed(int slot, boolean cash) {
        if (this == PET_EQUIP) {
            return isPetEquipStorageSlot(slot);
        }
        if (slot < 0 && allowed != null) {
            for (int allow : allowed) {
                if (slot == allow) {
                    return true;
                }
                if (cash && allow > -100 && slot == allow - 100) {
                    return true;
                }
            }
            return false;
        }
        return false;
    }

    public static EquipSlot getFromTextSlot(String slot) {
        if (slot != null && !slot.isEmpty()) {
            for (EquipSlot c : values()) {
                if (c.getName() != null && c.getName().equals(slot)) {
                    return c;
                }
            }
        }
        return PET_EQUIP;
    }
}
