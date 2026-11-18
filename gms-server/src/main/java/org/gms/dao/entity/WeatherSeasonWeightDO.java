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

/** 天气季节权重：每季每个天空 profile 的随机权重。 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Table("weather_season_weight")
public class WeatherSeasonWeightDO implements Serializable {
    @Serial
    private static final long serialVersionUID = 1L;

    @Id(keyType = KeyType.Auto)
    private Long id;
    private String season;
    private Integer profileId;
    private Integer weight;
    private Date createTime;
    private Date updateTime;
}
