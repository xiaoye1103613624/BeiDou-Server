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
 * CDK 卡密明细
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Table("xy_cdk_code")
public class CdkCodeDO implements Serializable {
    @Serial private static final long serialVersionUID = 1L;
    @Id(keyType = KeyType.Auto) private Long id;
    private Long batchId;
    private String code;
    private Integer status;
    private Integer characterId;
    private String characterName;
    private String exchangeIp;
    private Date exchangeTime;
    private Date createTime;
    /** 本卡可兑换次数 */
    private Integer maxExchange;
    /** 已兑换次数 */
    private Integer exchangeCount;
    /** 卡密备注 */
    private String remark;
}
