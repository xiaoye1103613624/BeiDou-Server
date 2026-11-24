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

/** 魔女森林奖池条目：奖项/权重/评级/生效时段（DB 权威，Web 可配）。 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Table("xy_witch_reward")
public class WitchRewardDO implements Serializable {
    @Serial
    private static final long serialVersionUID = 1L;

    @Id(keyType = KeyType.Auto)
    private Long id;
    private Integer poolType;       // 0=普通50池, 1=高级100池
    private Integer itemId;
    private Integer qty;
    private Integer weight;
    private Integer grade;          // 0..4，4=特殊奖励
    private LocalTime effectiveFrom;
    private LocalTime effectiveTo;
    private Integer enabled;
    private Integer sortOrder;
    private String remark;
    private Date createTime;
    private Date updateTime;
}
