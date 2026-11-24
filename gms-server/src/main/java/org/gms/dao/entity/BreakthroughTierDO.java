package org.gms.dao.entity;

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

/** 突破石档位：道具/成功率/破功值增量/生效时段（DB 权威，Web 可配）。 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Table("xy_breakthrough_tier")
public class BreakthroughTierDO implements Serializable {
    @Serial
    private static final long serialVersionUID = 1L;

    @Id(keyType = KeyType.Auto)
    private Long id;
    private Integer itemId;
    private Integer successRate;    // 0..100
    private Long delta;             // 成功增量
    private LocalTime effectiveFrom;
    private LocalTime effectiveTo;
    private Integer enabled;
    private Integer sortOrder;
    private String remark;
    private Date createTime;
    private Date updateTime;
}
