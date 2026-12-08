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
import java.util.Date;

/**
 * 战令等级与双轨奖励配置
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Table("xy_battlepass_level")
public class BattlePassLevelDO implements Serializable {
    @Serial private static final long serialVersionUID = 1L;
    @Id(keyType = KeyType.Auto) private Long id;
    private Integer seasonId;
    private Integer level;
    private Integer expRequired;
    private String freeReward;
    private String premiumReward;
    private Date createTime;
}
