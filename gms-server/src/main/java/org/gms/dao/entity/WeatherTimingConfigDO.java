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

/** 天气时序配置（单行）：游戏一天长度 / 天空重 roll 间隔 / 广播周期。 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Table("weather_timing_config")
public class WeatherTimingConfigDO implements Serializable {
    @Serial
    private static final long serialVersionUID = 1L;

    @Id(keyType = KeyType.Auto)
    private Long id;
    /** 游戏一整天 = 现实多少分钟（10..1440），默认 240。 */
    private Integer dayLengthMinutes;
    /** 天空自动重 roll 现实间隔分钟（1..720），默认 15。 */
    private Integer rollIntervalMinutes;
    /** 天气广播周期现实秒（10..600），默认 60；重启生效。 */
    private Integer broadcastIntervalSeconds;
    /** 是否启用该行：0=使用代码默认值。 */
    private Integer enabled;
    private String remark;
    private Date createTime;
    private Date updateTime;
}
