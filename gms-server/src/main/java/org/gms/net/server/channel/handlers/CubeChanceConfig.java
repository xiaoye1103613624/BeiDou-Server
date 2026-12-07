/*
 * CubeChanceConfig — 魔方 tier-up 概率表（197 TMS280 CubeConfig.CHANCE_DATA 移植）。
 *
 * 权威来源：E:/download/冒险岛TMS280/197/2026-05-16服务端带源码/server197/src/configs/CubeConfig.java:16
 *   @Property(key="chance.data", defaultValue={...}) —— 197 按道具 ID 的概率配置。
 * 原值语义：{道具ID: {"1":R→E%, "2":E→U%, "3":U→L%}}，含小数(4.76/2.55/0.97)。
 * 本表单位 = 0.1%（原%×10，四舍五入），与 0x371E successRate 字段同口径：
 *   客户端 successRate/10 + "." + successRate%10 + "%" → 48 显示 4.8%。
 * rank 语义：1=R→E, 2=E→U, 3=U→L；197 取 rank=装备state-16（Equip.java:1010）。
 *
 * [2026-12-07] 仅用于 0x371E 回包的概率展示（客户端标"参考"），不替代 EnhanceConfig
 * 的实际 roll 概率——避免改玩法；197 表是私服配置默认值，非本端实测。
 */
package org.gms.net.server.channel.handlers;

import java.util.HashMap;
import java.util.Map;

public final class CubeChanceConfig {
    private CubeChanceConfig() {}

    /** 道具ID → {rank1,rank2,rank3} 概率，单位0.1%（原197%×10）。逐字移植 CubeConfig.java:16。 */
    private static final Map<Integer, int[]> CHANCE = new HashMap<>();
    static {
        CHANCE.put(0,       new int[]{100, 100, 50});   // 默认 10/10/5
        CHANCE.put(5062000, new int[]{100,  50,  0});   // 红魔方 10/5/0
        CHANCE.put(5062001, new int[]{100,  50,  0});
        CHANCE.put(5062002, new int[]{ 71,  30, 11});   // 7.1/3/1.1
        CHANCE.put(5062005, new int[]{100, 100, 50});
        CHANCE.put(5062006, new int[]{100, 100, 50});
        CHANCE.put(5062009, new int[]{100, 100, 50});
        CHANCE.put(5062010, new int[]{150, 100, 50});   // 黑魔方 15/10/5
        CHANCE.put(5062090, new int[]{110, 100, 50});   // 11/10/5
        CHANCE.put(5062100, new int[]{100, 100, 50});
        CHANCE.put(5062103, new int[]{100, 100, 50});
        CHANCE.put(5062500, new int[]{100, 100, 50});
        CHANCE.put(5062501, new int[]{100, 100, 50});
        CHANCE.put(5062503, new int[]{100, 100, 50});
        CHANCE.put(5062024, new int[]{101, 100, 50});   // 10.10/10/5
        CHANCE.put(5062502, new int[]{ 48,  26, 10});   // 附加魔方 4.76/2.55/0.97
    }

    /** 取概率（单位0.1%，rank 1..3；越界按默认道具 rank3）。 */
    public static int chance(int itemid, int rank) {
        int[] row = CHANCE.getOrDefault(itemid, CHANCE.get(0));
        int idx = Math.max(1, Math.min(3, rank)) - 1;
        return row[idx];
    }
}
