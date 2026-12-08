package org.gms.model.dto;

import lombok.Builder;
import lombok.Data;

/** 野外 Boss 定义（只读展示，来自 Java 常量）。 */
@Data
@Builder
public class WildBossDefVO {
    private String defKey;
    private String name;
    private String category;
    private int mobId;
    private int mapId;
    private int baseIntervalSec;
    private String spawnStrategy;
    private boolean announce;
}
