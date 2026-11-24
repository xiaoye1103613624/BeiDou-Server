/*
 * ColoringPrismDye — 七彩棱镜（中文包）单条染色记录的不可变值对象。
 *
 * 主键是背包实例 ID（inventoryitemid），不是裸 itemId：
 * 这样两件同模板现金装备可以各自染成不同颜色（实现指南 §3.2）。
 * 下发到客户端时只带 itemId + HSL 的 float 位模式，不泄露实例主键（指南 §3.3）。
 *
 * HSL 语义（指南 §3.4 / §4.3，逐字遵守）：
 *   h ∈ [-180,180] 度、s ∈ [-1,1]、l ∈ [-1,1]；
 *   滑条 ±100 → h = v*1.8、s = v*0.007、l = v*0.0075。
 * 近零 HSL 视为「无染色」，编码/入库前过滤，避免无意义条目。
 */
package org.gms.server.coloring;

/** 一条已持久化的装备染色。 */
public record ColoringPrismDye(
        long inventoryItemId,  // 背包实例主键，来自 inventoryitems.inventoryitemid
        int characterId,       // 归属角色
        int itemId,            // WZ 模板 ID，客户端按它路由画布
        float hue,             // 色相偏移（度）
        float sat,             // 彩度偏移
        float light)           // 明度偏移
{
    /** 近零阈值与指南 §3.3 一致：|h|<0.01 && |s|<0.001 && |l|<0.001。 */
    public boolean isNearZero() {
        return Math.abs(hue) < 0.01f
                && Math.abs(sat) < 0.001f
                && Math.abs(light) < 0.001f;
    }
}
