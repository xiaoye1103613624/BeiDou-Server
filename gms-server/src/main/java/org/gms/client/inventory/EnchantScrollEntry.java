/*
 * 咒语痕迹卷轴品质条目（197 TMS280 → s9 移植，服务端数据层）。
 *
 * 来自197（只读参考，均已逐行实读，未改动 197 目录）：
 *   server197/src/client/inventory/EnchantScrollEntry.java（97 行）：43 个枚举
 *     （任务书称 42 个，以源码为准：4+4+4+4+4=20 组混合 + 3*7=21 单属性 + 还原/纯白 2 = 43），
 *     字段 scrollName/sucess/viewType/need/mask/values、构造器、getter、getName() 逐项照搬。
 *   server197/src/client/inventory/EnchantScrollFlag.java（33 行）：mask 位定义（见下方 Flag）。
 *   server197/src/handling/channel/handler/EnchantHandler.java:13-205 getScrollList：
 *     本类 getScrollList(int reqJob, boolean isWeapon) 的分支来源。
 *
 * 诚实边界（简化清单，联调前需 lead 知悉）：
 *   1) 197 getScrollList(Equip) 依据 reqJob + isWeapon + itemId/10000==108（手套）分支；
 *      s9 签名仅 reqJob + isWeapon，无法表达手套细分，统一走 armor 通用分支（197:133-198）。
 *   2) 197 中 if (equip.getUpgradeSlots() <= 0) ret.clear(); 由 handler 层承担，本类不处理。
 *   3) 197 的 getNeedRate(reqLevel) 倍率在 s9 未移植，need 原样下发；客户端按 need 展示。
 *   4) 本类只保证数据/分支正确，客户端 UI 与真机发包解析由 lead 另做，未做真机验证。
 */
package org.gms.client.inventory;

import java.util.ArrayList;
import java.util.List;

/**
 * 卷轴品质条目（来自197 EnchantScrollEntry）。
 */
public enum EnchantScrollEntry {
    // ===== 武器攻击/魔力混合卷轴（来自197 EnchantScrollEntry.java:4-23） =====
    攻击_力量_100("攻击(力量)", 100, 0, 20, Flag.力量.getValue() | Flag.物攻.getValue(), new int[]{3, 1}),
    攻击_力量_70("攻击(力量)", 70, 1, 25, Flag.力量.getValue() | Flag.物攻.getValue(), new int[]{5, 2}),
    攻击_力量_30("攻击(力量)", 30, 2, 31, Flag.力量.getValue() | Flag.物攻.getValue(), new int[]{7, 3}),
    攻击_力量_15("攻击(力量)", 15, 3, 39, Flag.力量.getValue() | Flag.物攻.getValue(), new int[]{9, 4}),

    魔力_智力_100("魔力(智力)", 100, 0, 20, Flag.智力.getValue() | Flag.魔攻.getValue(), new int[]{3, 1}),
    魔力_智力_70("魔力(智力)", 70, 1, 25, Flag.智力.getValue() | Flag.魔攻.getValue(), new int[]{5, 2}),
    魔力_智力_30("魔力(智力)", 30, 2, 31, Flag.智力.getValue() | Flag.魔攻.getValue(), new int[]{7, 3}),
    魔力_智力_15("魔力(智力)", 15, 3, 39, Flag.智力.getValue() | Flag.魔攻.getValue(), new int[]{9, 4}),

    攻击_敏捷_100("攻击(敏捷)", 100, 0, 20, Flag.敏捷.getValue() | Flag.物攻.getValue(), new int[]{3, 1}),
    攻击_敏捷_70("攻击(敏捷)", 70, 1, 25, Flag.敏捷.getValue() | Flag.物攻.getValue(), new int[]{5, 2}),
    攻击_敏捷_30("攻击(敏捷)", 30, 2, 31, Flag.敏捷.getValue() | Flag.物攻.getValue(), new int[]{7, 3}),
    攻击_敏捷_15("攻击(敏捷)", 15, 3, 39, Flag.敏捷.getValue() | Flag.物攻.getValue(), new int[]{9, 4}),

    攻击_运气_100("攻击(运气)", 100, 0, 20, Flag.运气.getValue() | Flag.物攻.getValue(), new int[]{3, 1}),
    攻击_运气_70("攻击(运气)", 70, 1, 25, Flag.运气.getValue() | Flag.物攻.getValue(), new int[]{5, 2}),
    攻击_运气_30("攻击(运气)", 30, 2, 31, Flag.运气.getValue() | Flag.物攻.getValue(), new int[]{7, 3}),
    攻击_运气_15("攻击(运气)", 15, 3, 39, Flag.运气.getValue() | Flag.物攻.getValue(), new int[]{9, 4}),

    攻击_体力_100("攻击(体力)", 100, 0, 20, Flag.Hp.getValue() | Flag.物攻.getValue(), new int[]{3, 1}),
    攻击_体力_70("攻击(体力)", 70, 1, 25, Flag.Hp.getValue() | Flag.物攻.getValue(), new int[]{5, 2}),
    攻击_体力_30("攻击(体力)", 30, 2, 31, Flag.Hp.getValue() | Flag.物攻.getValue(), new int[]{7, 3}),
    攻击_体力_15("攻击(体力)", 15, 3, 39, Flag.Hp.getValue() | Flag.物攻.getValue(), new int[]{9, 4}),

    // ===== 通用单属性卷轴（来自197 EnchantScrollEntry.java:24-44） =====
    攻击_100("攻击", 100, 0, 25, Flag.物攻.getValue(), new int[]{1}),
    攻击_70("攻击", 70, 2, 32, Flag.物攻.getValue(), new int[]{2}),
    攻击_30("攻击", 30, 3, 39, Flag.物攻.getValue(), new int[]{3}),

    魔力_100("魔力", 100, 0, 25, Flag.魔攻.getValue(), new int[]{1}),
    魔力_70("魔力", 70, 2, 32, Flag.魔攻.getValue(), new int[]{2}),
    魔力_30("魔力", 30, 3, 39, Flag.魔攻.getValue(), new int[]{3}),

    力量_100("力量", 100, 0, 25, Flag.力量.getValue(), new int[]{3}),
    力量_70("力量", 70, 2, 32, Flag.力量.getValue(), new int[]{4}),
    力量_30("力量", 30, 3, 39, Flag.力量.getValue(), new int[]{7}),

    体力_100("体力", 100, 0, 25, Flag.Hp.getValue(), new int[]{50}),
    体力_70("体力", 70, 2, 32, Flag.Hp.getValue(), new int[]{100}),
    体力_30("体力", 30, 3, 39, Flag.Hp.getValue(), new int[]{150}),

    智力_100("智力", 100, 0, 25, Flag.智力.getValue(), new int[]{3}),
    智力_70("智力", 70, 2, 32, Flag.智力.getValue(), new int[]{4}),
    智力_30("智力", 30, 3, 39, Flag.智力.getValue(), new int[]{7}),

    敏捷_100("敏捷", 100, 0, 25, Flag.敏捷.getValue(), new int[]{3}),
    敏捷_70("敏捷", 70, 2, 32, Flag.敏捷.getValue(), new int[]{4}),
    敏捷_30("敏捷", 30, 3, 39, Flag.敏捷.getValue(), new int[]{7}),

    运气_100("运气", 100, 0, 25, Flag.运气.getValue(), new int[]{3}),
    运气_70("运气", 70, 2, 32, Flag.运气.getValue(), new int[]{4}),
    运气_30("运气", 30, 3, 39, Flag.运气.getValue(), new int[]{7}),

    // ===== 特殊卷轴（来自197 EnchantScrollEntry.java:45-46） =====
    还原卷轴("还原卷轴", 30, 4, 7000, Flag.NULL.getValue(), new int[0]),
    纯白卷轴("纯白卷轴", 5, 5, 2000, Flag.NULL.getValue(), new int[0]);

    /**
     * mask 位定义（来自197 EnchantScrollFlag.java:3-18，逐位照搬）。
     * s9 原无此类，内嵌于此以保证 mask 位与 197 的映射可审计、非魔数。
     */
    public enum Flag {
        NULL(0), 物攻(1), 魔攻(2), 力量(4), 敏捷(8), 智力(16), 运气(32),
        物防(64), 魔防(128), Hp(256), Mp(512), 命中(1024), 回避(2048),
        跳跃(4096), 速度(8192);

        private final int value;

        Flag(final int value) {
            this.value = value;
        }

        public int getValue() {
            return this.value;
        }

        /** 来自197 EnchantScrollFlag.check(int)：按位与判定。 */
        public boolean check(final int mask) {
            return (mask & this.value) != 0x0;
        }
    }

    private final String scrollName;
    private final int sucess;      // 来自197 拼写（sucess）
    private final int viewType;
    private final int need;
    private final int mask;
    private final int[] values;

    EnchantScrollEntry(final String scrollName, final int sucess, final int viewType,
                       final int need, final int mask, final int[] values) {
        this.scrollName = scrollName;
        this.sucess = sucess;
        this.viewType = viewType;
        this.need = need;
        this.mask = mask;
        this.values = values;
    }

    public String getScrollName() {
        return this.scrollName;
    }

    public int getSucess() {
        return this.sucess;
    }

    public int getViewType() {
        return this.viewType;
    }

    public int getNeed() {
        return this.need;
    }

    public int getMask() {
        return this.mask;
    }

    public int[] getValues() {
        return this.values;
    }

    /** 来自197 EnchantScrollEntry.java:88-96 的显示名拼接规则。 */
    public String getName() {
        if (this.viewType == 4) {
            return "还原卷轴" + this.sucess + '%';
        } else if (this.viewType == 5) {
            return "纯白卷轴" + this.sucess + '%';
        }
        return this.sucess + "%" + this.scrollName + "卷轴";
    }

    /**
     * 按职业需求与武器/防具类型返回可用卷轴列表。
     * 来自197 EnchantHandler.getScrollList:13-205（分支逐项照搬，见类注释诚实边界）。
     */
    public static List<EnchantScrollEntry> getScrollList(int reqJob, boolean isWeapon) {
        List<EnchantScrollEntry> ret = new ArrayList<>();
        if (isWeapon) {
            // 来自197 EnchantHandler.java:16-96 武器分支
            switch (reqJob) {
                case 0: // 全职业武器：五组混合卷（20 条，197:18-39）
                    addGroup(ret, 攻击_力量_100, 攻击_力量_70, 攻击_力量_30, 攻击_力量_15,
                            魔力_智力_100, 魔力_智力_70, 魔力_智力_30, 魔力_智力_15,
                            攻击_敏捷_100, 攻击_敏捷_70, 攻击_敏捷_30, 攻击_敏捷_15,
                            攻击_运气_100, 攻击_运气_70, 攻击_运气_30, 攻击_运气_15,
                            攻击_体力_100, 攻击_体力_70, 攻击_体力_30, 攻击_体力_15);
                    break;
                case -1:
                case 1: // 战士：力量 + 体力（197:40-50）
                    addGroup(ret, 攻击_力量_100, 攻击_力量_70, 攻击_力量_30, 攻击_力量_15,
                            攻击_体力_100, 攻击_体力_70, 攻击_体力_30, 攻击_体力_15);
                    break;
                case 2: // 法师：魔力智力（197:51-56）
                    addGroup(ret, 魔力_智力_100, 魔力_智力_70, 魔力_智力_30, 魔力_智力_15);
                    break;
                case 4: // 弓手：敏捷 + 体力（197:57-66）
                    addGroup(ret, 攻击_敏捷_100, 攻击_敏捷_70, 攻击_敏捷_30, 攻击_敏捷_15,
                            攻击_体力_100, 攻击_体力_70, 攻击_体力_30, 攻击_体力_15);
                    break;
                case 8:
                case 24: // 飞侠：力量 + 敏捷 + 运气（197:67-81）
                    addGroup(ret, 攻击_力量_100, 攻击_力量_70, 攻击_力量_30, 攻击_力量_15,
                            攻击_敏捷_100, 攻击_敏捷_70, 攻击_敏捷_30, 攻击_敏捷_15,
                            攻击_运气_100, 攻击_运气_70, 攻击_运气_30, 攻击_运气_15);
                    break;
                case 16: // 海盗：力量 + 敏捷 + 体力（197:82-95）
                    addGroup(ret, 攻击_力量_100, 攻击_力量_70, 攻击_力量_30, 攻击_力量_15,
                            攻击_敏捷_100, 攻击_敏捷_70, 攻击_敏捷_30, 攻击_敏捷_15,
                            攻击_体力_100, 攻击_体力_70, 攻击_体力_30, 攻击_体力_15);
                    break;
                default:
                    break;
            }
        } else {
            // 来自197 EnchantHandler.java:133-198 armor 通用分支（手套细分无法在本签名表达，见类注释）
            switch (reqJob) {
                case 0: // 全职业：五属性（197:135-151）
                    addGroup(ret, 力量_100, 力量_70, 力量_30, 智力_100, 智力_70, 智力_30,
                            敏捷_100, 敏捷_70, 敏捷_30, 运气_100, 运气_70, 运气_30,
                            体力_100, 体力_70, 体力_30);
                    break;
                case 1: // 战士：力量 + 体力（197:152-159）
                    addGroup(ret, 力量_100, 力量_70, 力量_30, 体力_100, 体力_70, 体力_30);
                    break;
                case 2: // 法师：智力 + 体力（197:160-167）
                    addGroup(ret, 智力_100, 智力_70, 智力_30, 体力_100, 体力_70, 体力_30);
                    break;
                case 4: // 弓手：敏捷 + 体力（197:168-175）
                    addGroup(ret, 敏捷_100, 敏捷_70, 敏捷_30, 体力_100, 体力_70, 体力_30);
                    break;
                case 8: // 飞侠：力量 + 敏捷 + 运气（197:176-186）
                    addGroup(ret, 力量_100, 力量_70, 力量_30, 敏捷_100, 敏捷_70, 敏捷_30,
                            运气_100, 运气_70, 运气_30);
                    break;
                case 16: // 海盗：力量 + 敏捷 + 体力（197:187-197）
                    addGroup(ret, 力量_100, 力量_70, 力量_30, 敏捷_100, 敏捷_70, 敏捷_30,
                            体力_100, 体力_70, 体力_30);
                    break;
                default:
                    break;
            }
        }
        // 来自197 EnchantHandler.java:203-204：无条件追加还原卷轴 + 纯白卷轴
        ret.add(还原卷轴);
        ret.add(纯白卷轴);
        return ret;
    }

    private static void addGroup(List<EnchantScrollEntry> ret, EnchantScrollEntry... entries) {
        for (EnchantScrollEntry e : entries) {
            ret.add(e);
        }
    }
}
