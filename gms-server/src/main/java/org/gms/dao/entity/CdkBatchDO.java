package org.gms.dao.entity;

import com.fasterxml.jackson.annotation.JsonFormat;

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
 * CDK 卡密批次
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Table("xy_cdk_batch")
public class CdkBatchDO implements Serializable {
    @Serial private static final long serialVersionUID = 1L;
    @Id(keyType = KeyType.Auto) private Long id;
    private String batchName;
    private Integer rechargeAmount;
    private String rewardJson;
    private Integer totalCount;
    private Integer usedCount;
    private Integer enabled;
    private String createBy;
    /** 绑定礼包ID（优先于 reward_json） */
    private Long giftBagId;
    /** 兑换开始时间 */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss", timezone = "GMT+8")
    private Date exchangeStart;
    /** 兑换结束时间（过期无效） */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss", timezone = "GMT+8")
    private Date exchangeEnd;
    /** 每张卡默认兑换次数 */
    private Integer maxExchange;
    /** 备注 */
    private String remark;
    private Date createTime;
}
