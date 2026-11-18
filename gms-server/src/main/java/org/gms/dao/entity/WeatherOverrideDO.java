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

/** 天气天空/时间 override 持久化：含到期时间的自愈记录。 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Table("weather_override")
public class WeatherOverrideDO implements Serializable {
    @Serial
    private static final long serialVersionUID = 1L;

    @Id(keyType = KeyType.Auto)
    private Long id;
    private String scope;
    private Integer profileId;
    private Integer timeMinute;
    private Integer bareSky;
    private Long expireAt;
    private Integer enabled;
    private String remark;
    private Date createTime;
    private Date updateTime;
}
