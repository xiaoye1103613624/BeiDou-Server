package org.gms.model.dto;

import lombok.Builder;
import lombok.Data;

/** 野外 Boss 每频道状态（管理端 1 分钟轮询展示）。 */
@Data
@Builder
public class WildBossStateVO {
    private int worldId;
    private int channelId;
    private String defKey;
    private String name;
    private String category;
    private int mobId;
    private int mapId;
    private String status;
    private int mobObjectId;
    private long hp;
    private long maxHp;
    private long nextSpawnAt;
    private long lastKillAt;
    private int lastKillerCid;
    private String lastKillerName;
    private long baseIntervalSec;
    private long effectiveIntervalSec;
}
