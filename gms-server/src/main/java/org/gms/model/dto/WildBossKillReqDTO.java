package org.gms.model.dto;

import lombok.Data;

/** 野外 Boss 击杀记录筛选请求。 */
@Data
public class WildBossKillReqDTO {
    private Integer worldId;
    private Integer channelId;
    private String defKey;
    private Integer killerCid;
    private String killerName;
    private Long partyId;
    private Boolean mvp;
    /** 日期区间字符串 yyyy-MM-dd HH:mm:ss。 */
    private String from;
    private String to;
    private int offset;
    private int limit;
}
