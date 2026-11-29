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
 * 每日签到 28 天奖励配置（DB 权威，Web 可配）。
 * 每行一天：图标道具 + mesos + 发放物品列表（grantsJson，fastjson2 反序列化为 DailyCheckinRewards.Grant[]）。
 * 对齐 BreakthroughTierDO 的 MyBatis-Flex + Lombok 风格。
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Table("xy_daily_checkin_reward")
public class DailyCheckinRewardDO implements Serializable {
    @Serial
    private static final long serialVersionUID = 1L;

    @Id(keyType = KeyType.Auto)
    private Long id;
    private Integer day;            // 1..28，业务唯一键
    private Integer iconItemId;     // 展示图标道具 ID
    private Long mesos;             // 额外金币（原 Java 常量为 int，Long 兼容 DB BIGINT）
    private String grantsJson;      // [{"itemId":2000000,"qty":5}]
    private String remark;
    private Date createTime;
    private Date updateTime;
}
