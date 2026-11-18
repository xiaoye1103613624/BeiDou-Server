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

/** 天气地图区域归属覆盖：mapId→WeatherRegion。 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Table("weather_map_region")
public class WeatherMapRegionDO implements Serializable {
    @Serial
    private static final long serialVersionUID = 1L;

    @Id(keyType = KeyType.Auto)
    private Long id;
    private Integer mapId;
    private String regionName;
    private String remark;
    private Date createTime;
    private Date updateTime;
}
