package org.gms.model.dto;

import lombok.Data;

/** 野外 Boss 操作请求（立即刷/延迟/禁用/启用/改间隔共用）。 */
@Data
public class WildBossOpReqDTO {
    private int worldId;
    private int channelId;
    private String defKey;
    /** 延迟秒数（DELAY）或新间隔秒数（SET_INTERVAL）。 */
    private long seconds;
    /** 是否启用（ENABLE/DISABLE）。 */
    private Boolean enabled;
}
