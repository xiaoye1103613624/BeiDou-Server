/*
 * 精灵/怪物收藏实体（197 TMS280 MonsterFamiliar → s9 移植，服务端数据层）。
 *
 * 来源：197 src/client/MonsterFamiliar.java（309 行）字段清单，按任务书给定的字段子集移植。
 * 说明：197 原始 .java 文件在本机未找到（E:/project 全局搜索 + 三个服务端仓库全分支 git 历史
 *       均无 MonsterFamiliar.java），因此本类字段类型/语义以任务书内嵌的 197 字段清单为准，
 *       属于「按规格重建」，不是逐行反编译拷贝。等级/经验/加成常量均为重建占位，需用 197 真值校准。
 *
 * 风格：client/inventory 包（Item / Pet）使用显式 getter/setter，未使用 Lombok；
 *       本类沿用显式 getter/setter + Serializable（与 197 的 Serializable 语义对齐）。
 */
package org.gms.client.inventory;

import java.io.Serializable;

/**
 * 玩家精灵（怪物收藏）实例。一个实例对应一只已获得的精灵，
 * 由 {@link org.gms.service.FamiliarService} 以 characterId 维度缓存管理。
 *
 * <p><b>字段来源（197 MonsterFamiliar）</b>：
 * <pre>
 *   id / familiar / owner / exp / name / fh / grade(0-4) / level(1-5) /
 *   skill / option1 / option2 / option3 / index / pad / summon / lockStatus
 * </pre>
 *
 * <p><b>简化点（诚实标注）</b>：
 * <ol>
 *   <li>197 的 owner 可能持有 Character 引用；本 DTO 只存角色名字符串，避免实体与 DTO 互相持有。</li>
 *   <li>197 的 pad 为序列化对齐保留字段；s9 保留为 int，业务上不读写。</li>
 *   <li>exp/等级/加成算法未拿到 197 真值，当前使用本类常量（重建占位），见下方注释。</li>
 * </ol>
 */
public class MonsterFamiliar implements Serializable {
    private static final long serialVersionUID = 1L;

    // ========================================================================
    // 重建常量（非 197 原值；拿到 197 源码后需逐项校准）
    // ========================================================================
    /** 等级上限：197 规格 level=1..5。 */
    public static final byte MAX_LEVEL = 5;
    /** 品级上限：197 规格 grade=0..4。 */
    public static final byte MAX_GRADE = 4;
    /** 每级基础经验（重建占位值；197 真实曲线待校准）。 */
    public static final int BASE_EXP_PER_LEVEL = 1000;

    // ========================================================================
    // 197 字段
    // ========================================================================
    private int id;             // 精灵实例唯一 id（197 id）
    private int familiar;       // 精灵模板/怪物 id（197 familiar，对应 structs 配置键）
    private String owner = "";  // 拥有者角色名（197 owner，s9 简化为字符串）
    private int exp;            // 当前经验（197 exp；回包按 int 写出）
    private String name = "";   // 精灵昵称（197 name）
    private int fh;             // 197 fh（原字段保留，业务暂不使用）
    private byte grade;         // 品级 0-4（197 grade）
    private byte level = 1;     // 等级 1-5（197 level）
    private int skill;          // 技能 id（197 skill）
    private int option1;        // 附加选项 1（197 option1）
    private int option2;        // 附加选项 2（197 option2）
    private int option3;        // 附加选项 3（197 option3）
    private int index;          // 列表下标（197 index）
    private int pad;            // 序列化对齐保留（197 pad）
    private byte summon;        // 召唤标记：0=未召唤 1=召唤中（197 summon）
    private byte lockStatus;    // 锁定状态：0=未锁定 1=锁定（197 lockStatus）

    public MonsterFamiliar() {
    }

    /** 便捷构造：仅填必要字段，其余走默认值，供 addFamiliar 与 DB 装载使用。 */
    public MonsterFamiliar(int id, int familiar, String name) {
        this.id = id;
        this.familiar = familiar;
        this.name = name == null ? "" : name;
    }

    // ========================================================================
    // 197 getLevel / 增长 / 加成方法的 s9 重建版
    // ========================================================================

    /** 197 getLevel：当前等级。 */
    public byte getLevel() {
        return level;
    }

    /** 升到下一级所需经验：基础值 × 当前等级（重建公式，非 197 真值）。 */
    public int getExpNeededForNextLevel() {
        if (level >= MAX_LEVEL) {
            return Integer.MAX_VALUE;
        }
        return BASE_EXP_PER_LEVEL * level;
    }

    /** 是否可以升级（经验达到阈值且未满级）。 */
    public boolean canLevelUp() {
        return level < MAX_LEVEL && exp >= getExpNeededForNextLevel();
    }

    /** 增长经验；返回是否刚好达到可升级阈值。升级动作本身由 FamiliarService.levelUp 完成。 */
    public boolean addExp(int amount) {
        if (amount <= 0 || level >= MAX_LEVEL) {
            return false;
        }
        this.exp += amount;
        return canLevelUp();
    }

    /** 内部升级（扣经验、提升等级）；由 FamiliarService 在材料校验通过后调用。 */
    public boolean levelUpInternal() {
        if (!canLevelUp()) {
            return false;
        }
        this.exp -= getExpNeededForNextLevel();
        this.level++;
        return true;
    }

    /** 197 加成方法的重建版：三项 option 之和 + 品级×等级的基础加成。 */
    public int getTotalBonus() {
        return option1 + option2 + option3 + grade * level;
    }

    /** 是否处于召唤中（summon!=0）。 */
    public boolean isSummoned() {
        return summon != 0;
    }

    // ========================================================================
    // getter / setter（全部字段，显式风格，对齐 Item / Pet）
    // ========================================================================

    public int getId() {
        return id;
    }

    public void setId(int id) {
        this.id = id;
    }

    public int getFamiliar() {
        return familiar;
    }

    public void setFamiliar(int familiar) {
        this.familiar = familiar;
    }

    public String getOwner() {
        return owner;
    }

    public void setOwner(String owner) {
        this.owner = owner == null ? "" : owner;
    }

    public int getExp() {
        return exp;
    }

    public void setExp(int exp) {
        this.exp = exp;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name == null ? "" : name;
    }

    public int getFh() {
        return fh;
    }

    public void setFh(int fh) {
        this.fh = fh;
    }

    public byte getGrade() {
        return grade;
    }

    public void setGrade(byte grade) {
        this.grade = grade;
    }

    public void setLevel(byte level) {
        this.level = level;
    }

    public int getSkill() {
        return skill;
    }

    public void setSkill(int skill) {
        this.skill = skill;
    }

    public int getOption1() {
        return option1;
    }

    public void setOption1(int option1) {
        this.option1 = option1;
    }

    public int getOption2() {
        return option2;
    }

    public void setOption2(int option2) {
        this.option2 = option2;
    }

    public int getOption3() {
        return option3;
    }

    public void setOption3(int option3) {
        this.option3 = option3;
    }

    public int getIndex() {
        return index;
    }

    public void setIndex(int index) {
        this.index = index;
    }

    public int getPad() {
        return pad;
    }

    public void setPad(int pad) {
        this.pad = pad;
    }

    public byte getSummon() {
        return summon;
    }

    public void setSummon(byte summon) {
        this.summon = summon;
    }

    public byte getLockStatus() {
        return lockStatus;
    }

    public void setLockStatus(byte lockStatus) {
        this.lockStatus = lockStatus;
    }

    @Override
    public String toString() {
        return "MonsterFamiliar{id=" + id + ", familiar=" + familiar + ", name='" + name + '\''
                + ", grade=" + grade + ", level=" + level + ", exp=" + exp + ", summon=" + summon + '}';
    }
}
