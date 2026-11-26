package org.gms.model.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@AllArgsConstructor
@NoArgsConstructor
@Builder
public class InventoryEquipRtnDTO {
    /**
     * 自增id，对应inventoryequipmentid
     */
    private Long id;
    /**
     * 外键，关联inventoryitems表id
     */
    private Long inventoryItemId;
    /**
     * 砸券次数，对应upgradeslots
     */
    private Byte upgradeSlots;
    /**
     * 装备等级，对应level
     */
    private Byte level;
    /**
     * 力量，对应str
     */
    private Short attStr;
    /**
     * 敏捷，对应dex
     */
    private Short attDex;
    /**
     * 智力，对应int
     */
    private Short attInt;
    /**
     * 运气，对应luk
     */
    private Short attLuk;
    /**
     * 血量，对应hp
     */
    private Short hp;
    /**
     * 蓝量，对应mp
     */
    private Short mp;
    /**
     * 物理攻击，对应watk
     */
    private Short pAtk;
    /**
     * 魔法攻击，对应matk
     */
    private Short mAtk;
    /**
     * 物理防御，对应wdef
     */
    private Short pDef;
    /**
     * 魔法防御，对应mDef
     */
    private Short mDef;
    /**
     * 命中，对应acc
     */
    private Short acc;
    /**
     * 回避，对应avoid
     */
    private Short avoid;
    /**
     * 攻速，对应hands
     */
    private Short hands;
    /**
     * 移速，对应speed
     */
    private Short speed;
    /**
     * 跳跃力，对应jump
     */
    private Short jump;
    /**
     * 锁定，对应locked
     */
    private Integer locked;
    /**
     * 锤子次数，对应vicious
     */
    private Short vicious;
    /**
     * 装备升级等级，对应itemlevel
     */
    private Byte itemLevel;
    /**
     * 装备升级经验，对应itemexp
     */
    private Integer itemExp;
    /**
     * 戒指id，对应ringid
     */
    private Integer ringId;

    // ===== 2026-11-25 强化字段补全（197 option id 语义）：登录 DTO 链路之前完全没读这些 =====
    private Integer potential1;
    private Integer potential2;
    private Integer potential3;
    private Integer bonusPotential1;
    private Integer bonusPotential2;
    private Integer bonusPotential3;
    private Byte potState;
    private Byte addState;
    private Integer spark;
    private Integer soul;
    private Integer starForce;
    // 火花 19 维（V1.11.35 列）
    private Short nstr;
    private Short ndex;
    private Short nint;
    private Short nluk;
    private Short nhp;
    private Short nmp;
    private Short nwatk;
    private Short nmatk;
    private Short nwdef;
    private Short nmdef;
    private Short nacc;
    private Short navoid;
    private Short nhands;
    private Short nspeed;
    private Short njump;
    private Short nbossDamage;
    private Short nignorePDR;
    private Short ntotalDamage;
    private Short nallStat;
    // ===== 2026-11-26 突破三件套补全（197 武器突破）：登录 DTO 链路之前没读这些，
    // 导致 DB limitBreak/addLimitPoint/addLimitNum 有值但发包为 0、tooltip 不显示突破行 =====
    private Long limitBreak;
    private Long addLimitPoint;
    private Integer addLimitNum;
}
