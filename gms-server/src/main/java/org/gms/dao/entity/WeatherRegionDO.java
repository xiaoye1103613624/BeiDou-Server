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

/** 天气区域表现配置：夜间染色 tint / 强制天空 / 季节权重偏向。 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Table("weather_region")
public class WeatherRegionDO implements Serializable {
    @Serial
    private static final long serialVersionUID = 1L;

    @Id(keyType = KeyType.Auto)
    private Long id;
    private String regionName;
    private Integer forcedProfile;
    private Integer tintRgb;
    private String biasCsv;
    private Integer enabled;
    private String remark;
    private Date createTime;
    private Date updateTime;
}
