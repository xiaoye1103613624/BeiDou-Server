package org.gms.model.dto;

import com.mybatisflex.annotation.Column;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.gms.client.inventory.Equip;
import org.gms.client.inventory.Item;

import java.util.Optional;

@Data
@AllArgsConstructor
@NoArgsConstructor
@Builder
public class InventorySearchRtnDTO {
    /**
     * 自增id，对应inventoryitemid
     */
    private Long id;
    /**
     * 角色id
     */
    private Integer characterId;
    /**
     * 物品id，对应itemid
     */
    private Integer itemId;
    /**
     * 物品类型，对应type
     * @see org.gms.client.inventory.ItemFactory
     */
    private Integer itemType;
    /**
     * 背包栏类型，对应inventorytype
     * @see org.gms.client.inventory.InventoryType
     */
    private Byte inventoryType;
    /**
     * 物品位置，对应position
     */
    private Short position;
    /**
     * 物品数量，对应quantity
     */
    private Short quantity;
    /**
     * 制作者，对应owner
     */
    private String owner;
    /**
     * 宠物id，对应petid
     */
    private Integer petId;
    /**
     * 物品标记，对应flag
     */
    private Short flag;
    /**
     * 物品有效期，对应expiration
     */
    private Long expiration;
    /**
     * 送礼人，对应giftFrom
     */
    private String giftFrom;
    /**
     * 是否在线
     */
    private boolean online;
    /**
     * 是否装备，判断子表inventoryequipment是否有数据
     */
    private boolean equipment;
    /**
     * 装备信息，equipment为true时有值
     */
    private InventoryEquipRtnDTO inventoryEquipment;

    /**
     *
     * 物品名称，根据itemID返回。
     */
    private String itemName;

    public Item toItem() {
        Item item;
        if (isEquipment()) {
            Equip equip = new Equip(getItemId(), getPosition());
            equip.setUpgradeSlots(Optional.ofNullable(getInventoryEquipment().getUpgradeSlots()).orElse((byte) 0));
            equip.setLevel(Optional.ofNullable(getInventoryEquipment().getLevel()).orElse((byte) 0));
            equip.setStr(Optional.ofNullable(getInventoryEquipment().getAttStr()).orElse((short) 0));
            equip.setDex(Optional.ofNullable(getInventoryEquipment().getAttDex()).orElse((short) 0));
            equip.setInt(Optional.ofNullable(getInventoryEquipment().getAttInt()).orElse((short) 0));
            equip.setLuk(Optional.ofNullable(getInventoryEquipment().getAttLuk()).orElse((short) 0));
            equip.setHp(Optional.ofNullable(getInventoryEquipment().getHp()).orElse((short) 0));
            equip.setMp(Optional.ofNullable(getInventoryEquipment().getMp()).orElse((short) 0));
            equip.setWatk(Optional.ofNullable(getInventoryEquipment().getPAtk()).orElse((short) 0));
            equip.setMatk(Optional.ofNullable(getInventoryEquipment().getMAtk()).orElse((short) 0));
            equip.setWdef(Optional.ofNullable(getInventoryEquipment().getPDef()).orElse((short) 0));
            equip.setMdef(Optional.ofNullable(getInventoryEquipment().getMDef()).orElse((short) 0));
            equip.setAcc(Optional.ofNullable(getInventoryEquipment().getAcc()).orElse((short) 0));
            equip.setAvoid(Optional.ofNullable(getInventoryEquipment().getAvoid()).orElse((short) 0));
            equip.setHands(Optional.ofNullable(getInventoryEquipment().getHands()).orElse((short) 0));
            equip.setSpeed(Optional.ofNullable(getInventoryEquipment().getSpeed()).orElse((short) 0));
            equip.setJump(Optional.ofNullable(getInventoryEquipment().getJump()).orElse((short) 0));
            equip.setVicious(Optional.ofNullable(getInventoryEquipment().getVicious()).orElse((short) 0));
            equip.setItemLevel(Optional.ofNullable(getInventoryEquipment().getItemLevel()).orElse((byte) 0));
            equip.setItemExp(Optional.ofNullable(getInventoryEquipment().getItemExp()).orElse(0));
            equip.setRingId(Optional.ofNullable(getInventoryEquipment().getRingId()).orElse(0));
            // 2026-11-25 强化字段：DTO → Equip（登录/背包加载链路，之前完全缺失，导致发包 potential=0）
            InventoryEquipRtnDTO eq = getInventoryEquipment();
            equip.setPotential1(Optional.ofNullable(eq.getPotential1()).orElse(0));
            equip.setPotential2(Optional.ofNullable(eq.getPotential2()).orElse(0));
            equip.setPotential3(Optional.ofNullable(eq.getPotential3()).orElse(0));
            equip.setBonusPotential1(Optional.ofNullable(eq.getBonusPotential1()).orElse(0));
            equip.setBonusPotential2(Optional.ofNullable(eq.getBonusPotential2()).orElse(0));
            equip.setBonusPotential3(Optional.ofNullable(eq.getBonusPotential3()).orElse(0));
            equip.setPotState(Optional.ofNullable(eq.getPotState()).orElse((byte) 0));
            equip.setAddState(Optional.ofNullable(eq.getAddState()).orElse((byte) 0));
            equip.setSpark(Optional.ofNullable(eq.getSpark()).orElse(0));
            equip.setSoul(Optional.ofNullable(eq.getSoul()).orElse(0));
            equip.setStarForce(Optional.ofNullable(eq.getStarForce()).orElse(0));
            // 火花 19 维（任一非零才建容器）
            if (eq.getNwatk() != null || eq.getNbossDamage() != null || eq.getNstr() != null) {
                org.gms.client.inventory.NirvanaFlame nf = new org.gms.client.inventory.NirvanaFlame();
                nf.setNstr(Optional.ofNullable(eq.getNstr()).orElse((short) 0));
                nf.setNdex(Optional.ofNullable(eq.getNdex()).orElse((short) 0));
                nf.setNint(Optional.ofNullable(eq.getNint()).orElse((short) 0));
                nf.setNluk(Optional.ofNullable(eq.getNluk()).orElse((short) 0));
                nf.setNhp(Optional.ofNullable(eq.getNhp()).orElse((short) 0));
                nf.setNmp(Optional.ofNullable(eq.getNmp()).orElse((short) 0));
                nf.setNwatk(Optional.ofNullable(eq.getNwatk()).orElse((short) 0));
                nf.setNmatk(Optional.ofNullable(eq.getNmatk()).orElse((short) 0));
                nf.setNwdef(Optional.ofNullable(eq.getNwdef()).orElse((short) 0));
                nf.setNmdef(Optional.ofNullable(eq.getNmdef()).orElse((short) 0));
                nf.setNacc(Optional.ofNullable(eq.getNacc()).orElse((short) 0));
                nf.setNavoid(Optional.ofNullable(eq.getNavoid()).orElse((short) 0));
                nf.setNhands(Optional.ofNullable(eq.getNhands()).orElse((short) 0));
                nf.setNspeed(Optional.ofNullable(eq.getNspeed()).orElse((short) 0));
                nf.setNjump(Optional.ofNullable(eq.getNjump()).orElse((short) 0));
                nf.setNbossDamage(Optional.ofNullable(eq.getNbossDamage()).orElse((short) 0));
                nf.setNignorePDR(Optional.ofNullable(eq.getNignorePDR()).orElse((short) 0));
                nf.setNtotalDamage(Optional.ofNullable(eq.getNtotalDamage()).orElse((short) 0));
                nf.setNallStat(Optional.ofNullable(eq.getNallStat()).orElse((short) 0));
                equip.setNirvanaFlame(nf);
            }
            // 2026-11-26 突破三件套（DTO → Equip）：DB有值但登录读成0的根因，补上
            equip.setLimitBreak(Optional.ofNullable(eq.getLimitBreak()).orElse(0L));
            equip.setAddLimitPoint(Optional.ofNullable(eq.getAddLimitPoint()).orElse(0L));
            equip.setAddLimitNum(Optional.ofNullable(eq.getAddLimitNum()).orElse(0));
            item = equip;
        } else {
            item = new Item(getItemId(), getPosition(), getQuantity(), getPetId());
        }
        item.setOwner(getOwner());
        item.setExpiration(getExpiration());
        item.setGiftFrom(getGiftFrom());
        item.setFlag(getFlag());
        return item;
    }
}
