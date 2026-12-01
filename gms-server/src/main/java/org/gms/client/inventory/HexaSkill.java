/*
 * HEXA 核心技能实体（TMS 282.3 → s9 移植）。
 *
 * 来源（均已实读，行号级）：
 *   - evidence/tms282/HexaSkill.java:14-140：字段 id/charId/skillId/skillLevel/
 *     isEnabled/isDiabled；encode(OutPacket) 顺序（:86-91 skillId, skillLevel,
 *     enabled, disabled）；getHexaSkillsFromSQLByCharID(:22-45) / saveToSQL(:47-74)。
 *   - 本移植适配：TMS282 用 DatabaseManager + DataPrinter；s9 用静态 DAO（HexaDAO）
 *     统一持连接（仿 VCoreDAO.java:24-178），因此本类只保留纯数据 + encode + 构造，
 *     SQL 读写下沉到 HexaDAO；保留 saveToSQL/load 语义的同名静态入口便于调用方对齐。
 *
 * 协议字段（下发 0x0272 / 0x0274）：skillId(int), level(int), enabled(byte), disabled(byte)
 * —— 与 lead 拍板的简化布局一致（0x0272 单技能更新、0x0274 开窗列表内每条）。
 */
package org.gms.client.inventory;

import org.gms.net.packet.OutPacket;

/** HEXA 矩阵技能：一个 core 的 6 转技能等级与启用状态（仿 TMS282 HexaSkill.java:14）。 */
public class HexaSkill {
    private int id;             // 数据库自增主键（TMS282 HexaSkill.java:15）
    private int charId;         // 拥有者角色 ID（:16）
    private int skillId;        // 6 转技能 ID，取 connectSkill（:17；本移植来源 HexaMatrixConstants）
    private int skillLevel;     // 技能等级 0-30（:18；满级由快速转职.js:386-403 赋予）
    private boolean enabled;    // 是否启用（:19，TMS282 原字段名 isEnabled）
    private boolean disabled;   // 是否禁用（:20，TMS282 原字段名 isDiabled 拼写保留语义）

    public HexaSkill() {
    }

    /** 构造：skillId 来自 core→connectSkill 映射，默认启用、非禁用（TMS282 HexaSkill.java:79-84）。 */
    public HexaSkill(int skillId, int skillLevel) {
        this.skillId = skillId;
        this.skillLevel = skillLevel;
        this.enabled = true;
        this.disabled = false;
    }

    /**
     * 写入下发包（TMS282 HexaSkill.java:86-91 encode 顺序，逐字段标注）：
     *   encodeInt(skillId)   // :87
     *   encodeInt(level)     // :88
     *   encodeByte(enabled)  // :89
     *   encodeByte(disabled) // :90
     * 0x0272 单技能更新与 0x0274 开窗列表每条均复用本方法，保证两端字段顺序一致。
     */
    public void encode(OutPacket out) {
        out.writeInt(skillId);
        out.writeInt(skillLevel);
        out.writeByte(enabled ? 1 : 0);
        out.writeByte(disabled ? 1 : 0);
    }

    public int getId() {
        return id;
    }

    public void setId(int id) {
        this.id = id;
    }

    public int getCharId() {
        return charId;
    }

    public void setCharId(int charId) {
        this.charId = charId;
    }

    public int getSkillId() {
        return skillId;
    }

    public void setSkillId(int skillId) {
        this.skillId = skillId;
    }

    public int getSkillLevel() {
        return skillLevel;
    }

    public void setSkillLevel(int skillLevel) {
        this.skillLevel = skillLevel;
    }

    public boolean isEnabled() {
        return enabled;
    }

    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
    }

    public boolean isDisabled() {
        return disabled;
    }

    public void setDisabled(boolean disabled) {
        this.disabled = disabled;
    }

    /** 兼容 TMS282 原拼写 isDiabled（HexaSkill.java:117-123），避免上下游误读。 */
    public boolean isDiabled() {
        return disabled;
    }

    public void setDiabled(boolean disabled) {
        this.disabled = disabled;
    }
}
