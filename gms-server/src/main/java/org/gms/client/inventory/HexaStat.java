/*
 * HEXA 核心属性（Stat Core）实体（TMS 282.3 → s9 移植）。
 *
 * 来源（均已实读，行号级）：
 *   - evidence/tms282/HexaStat.java:15-156：字段 id/charId/preset/coreId/stats；
 *     stats 为 Map<Integer, Tuple<HexaCore.HexaStatType,Integer>>（slot→类型+等级），
 *     getStatByIndex(:103-108)/getLevelByIndex(:110-115)，
 *     getHexaStatsFromSQLByCharID(:23-53)/saveToSQL(:55-94) 用 stat0/level0..stat2/level2 列。
 *   - s9 无 HexaCore / HexaStatType 类（全库 grep 0 命中），故 stats 适配为
 *     Map<Integer, int[]>（slot→{statType, level}），语义等价，不臆造不存在的依赖类。
 *
 * 协议字段（下发 0x0273 / 0x0274 每条）：preset(int), coreId(int), s1(int), s2(int), s3(int)
 * —— s1/s2/s3 为三个 stat 槽位的类型值（-1=空），等级不在简化布局内（lead 拍板）。
 */
package org.gms.client.inventory;

import org.gms.net.packet.OutPacket;

/** HEXA 矩阵属性核心：一个 preset 的三属性槽配置（仿 TMS282 HexaStat.java:15）。 */
public class HexaStat {
    private int id;             // 数据库自增主键（TMS282 HexaStat.java:17）
    private int charId;         // 拥有者角色 ID（:18）
    private int preset;         // 预设槽位 0/1/2（:19，DB 列名 index）
    private int coreId;         // 属性核心 ID 50000000/1/2（:20）
    /** slot(0/1/2) → {statType(-1=空), level}；TMS282 Tuple<HexaStatType,Integer> 的 s9 等价（:21）。 */
    private java.util.Map<Integer, int[]> stats = new java.util.HashMap<>();

    public HexaStat() {
    }

    /** 构造（TMS282 HexaStat.java:98-101）：coreId + preset，初始空 stats。 */
    public HexaStat(int coreId, int preset) {
        this.coreId = coreId;
        this.preset = preset;
    }

    /** 属性类型（TMS282 HexaStat.java:103-108：无值返回 -1）。 */
    public int getStatByIndex(int index) {
        int[] v = stats.get(index);
        return v == null ? -1 : v[0];
    }

    /** 属性等级（TMS282 HexaStat.java:110-115：无值返回 0）。 */
    public int getLevelByIndex(int index) {
        int[] v = stats.get(index);
        return v == null ? 0 : v[1];
    }

    /** 设置某槽位的类型和等级（本移植新增，供 type2 属性操作写入）。 */
    public void setStat(int index, int statType, int level) {
        stats.put(index, new int[]{statType, level});
    }

    /**
     * 写入下发包（lead 拍板简化布局，0x0273 / 0x0274 每条）：
     *   preset(int), coreId(int), s1(int), s2(int), s3(int)
     * s1/s2/s3 = 三槽 statType（-1=空），与 HexaDAO 的 stat0/1/2 列同值。
     */
    public void encode(OutPacket out) {
        out.writeInt(preset);
        out.writeInt(coreId);
        out.writeInt(getStatByIndex(0));
        out.writeInt(getStatByIndex(1));
        out.writeInt(getStatByIndex(2));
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

    public int getPreset() {
        return preset;
    }

    public void setPreset(int preset) {
        this.preset = preset;
    }

    public int getCoreId() {
        return coreId;
    }

    public void setCoreId(int coreId) {
        this.coreId = coreId;
    }

    public java.util.Map<Integer, int[]> getStats() {
        return stats;
    }

    public void setStats(java.util.Map<Integer, int[]> stats) {
        this.stats = stats;
    }
}
