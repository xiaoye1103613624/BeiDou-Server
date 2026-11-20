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
 * 天气现实化强度配置（单行）：9 个天空各自的强度档（0=轻/1=中/2=强）。
 * 行序即天气 profile id（WeatherProfile.java），禁止中间插入。
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Table("weather_intensity_config")
public class WeatherIntensityConfigDO implements Serializable {
    @Serial
    private static final long serialVersionUID = 1L;

    @Id(keyType = KeyType.Auto)
    private Long id;

    private Integer clearIntensity;
    private Integer rainIntensity;
    private Integer snowIntensity;
    private Integer overcastIntensity;
    private Integer stormIntensity;
    private Integer blizzardIntensity;
    private Integer leavesIntensity;
    private Integer blossomIntensity;
    private Integer sandstormIntensity;

    /** 1=该行生效；0=使用代码默认档（参考 sky 语义映射）。 */
    private Integer enabled;
    private String remark;
    private Date createTime;
    private Date updateTime;

    /** 按 profile id 取强度（0..8），越界/空值回 1（中）。 */
    public int intensityOf(int profileId) {
        Integer v = switch (profileId) {
            case 0 -> clearIntensity;
            case 1 -> rainIntensity;
            case 2 -> snowIntensity;
            case 3 -> overcastIntensity;
            case 4 -> stormIntensity;
            case 5 -> blizzardIntensity;
            case 6 -> leavesIntensity;
            case 7 -> blossomIntensity;
            case 8 -> sandstormIntensity;
            default -> null;
        };
        return v == null ? 1 : Math.max(0, Math.min(2, v));
    }
}
