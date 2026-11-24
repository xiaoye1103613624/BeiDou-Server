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
import java.math.BigDecimal;
import java.util.Date;

/**
 * 天气 × 元素伤害倍率规则（2026-11-23）。
 * 唯一键 (sky_id, element, scope)：sky_id 0..8=WeatherProfile.id，9=夜晚伪天空；
 * scope 0=玩家技能 / 1=怪物承受 / 2=怪物攻击；element=Element.getValue()。
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Table("weather_element_rule")
public class WeatherElementRuleDO implements Serializable {
    @Serial
    private static final long serialVersionUID = 1L;

    @Id(keyType = KeyType.Auto)
    private Long id;

    private Integer skyId;
    private Integer element;
    private Integer scope;
    private BigDecimal multiplier;
    private Integer enabled;
    private String remark;
    private Date createTime;
    private Date updateTime;
}
