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
 * 战令奖励领取记录
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Table("xy_battlepass_claim")
public class BattlePassClaimDO implements Serializable {
    @Serial private static final long serialVersionUID = 1L;
    @Id(keyType = KeyType.Auto) private Long id;
    private Integer seasonId;
    private Integer characterId;
    private Integer level;
    private String track;
    private Date claimTime;
}
