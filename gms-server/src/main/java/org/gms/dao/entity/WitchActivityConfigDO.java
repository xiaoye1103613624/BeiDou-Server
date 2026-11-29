package org.gms.dao.entity;

import com.mybatisflex.annotation.Column;
import com.mybatisflex.annotation.Id;
import com.mybatisflex.annotation.KeyType;
import com.mybatisflex.annotation.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalTime;
import java.util.Date;

/** 魔女森林全局活动配置：单行控制消耗/十连/奇迹时间/轮换周期（DB 权威，Web 可配）。 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Table("xy_witch_activity_config")
public class WitchActivityConfigDO implements Serializable {
    @Serial
    private static final long serialVersionUID = 1L;

    @Id(keyType = KeyType.Auto)
    private Long id;
    @Column("cost_50")
    private Integer cost50;
    @Column("cost_100")
    private Integer cost100;
    private Integer tenDrawCount;
    private LocalTime miracleFrom;
    private LocalTime miracleTo;
    private Integer cycleMinutes;
    private Date endAt;             // 活动截止时间；NULL=常驻
    private Integer enabled;
    private String remark;
    private Date createTime;
    private Date updateTime;
}
