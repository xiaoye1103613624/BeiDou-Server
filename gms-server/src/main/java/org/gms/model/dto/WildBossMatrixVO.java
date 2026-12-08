package org.gms.model.dto;

import lombok.Builder;
import lombok.Data;

import java.util.List;
import java.util.Map;

/** 野外 Boss 矩阵视图：一个 Boss 一行，每个频道一个状态单元格。 */
@Data
@Builder
public class WildBossMatrixVO {
    /** 可选大区列表。 */
    private List<Integer> worlds;
    /** 大区 id -> 名称（event_message，如 XiaoYE），供前端显示。 */
    private Map<Integer, String> worldNames;
    /** 当前查看的大区。 */
    private int worldId;
    /** 当前大区的频道号列表（1-based）。 */
    private List<Integer> channels;
    /** 全局倍率刷新间隔说明（boss_respawn_mob_time_rate）。 */
    private float timeRate;
    /** Boss 行。 */
    private List<Row> rows;

    @Data
    @Builder
    public static class Row {
        private String defKey;
        private String name;
        private String category;
        private int mobId;
        private int mapId;
        /** Boss 等级（wz info.level）。 */
        private int level;
        /** Boss 最大HP（wz info.maxHP，定义值）。 */
        private long maxHp;
        /** 基础间隔秒（定义值）。 */
        private long baseIntervalSec;
        /** 实际间隔秒（含全局倍率）。 */
        private long effectiveIntervalSec;
        /** channelId -> 单元格状态。 */
        private Map<Integer, Cell> cells;
        /** 是否含死亡线路（供前端默认勾选）。 */
        private boolean hasDead;
        /** 是否全部禁用。 */
        private boolean allDisabled;
    }

    @Data
    @Builder
    public static class Cell {
        private String status;
        private long hp;
        private long maxHp;
        private long nextSpawnAt;
        private long lastKillAt;
        private String lastKillerName;
        private int mobObjectId;
    }
}
