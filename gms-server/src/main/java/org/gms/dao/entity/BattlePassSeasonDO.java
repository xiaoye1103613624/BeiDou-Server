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
 * 战令赛季配置
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Table("xy_battlepass_season")
public class BattlePassSeasonDO implements Serializable {
    @Serial private static final long serialVersionUID = 1L;
    @Id(keyType = KeyType.Auto) private Integer id;
    private String name;
    private Date startTime;
    private Date endTime;
    private Integer expPerSponsor;
    private Integer premiumPrice;
    private Integer enabled;
    private Date createTime;
    private Date updateTime;
}
