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
 * CDK 兑换审计日志
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Table("xy_cdk_exchange_log")
public class CdkExchangeLogDO implements Serializable {
    @Serial private static final long serialVersionUID = 1L;
    @Id(keyType = KeyType.Auto) private Long id;
    private Long codeId;
    private Integer accountId;
    private String accountName;
    private Integer characterId;
    private Integer rechargeAmount;
    private String rewardJson;
    private Integer result;
    private String failReason;
    private Date exchangeTime;
}
