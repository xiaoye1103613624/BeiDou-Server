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
 * GiftBagDO
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Table("xy_gift_bag")
public class GiftBagDO implements Serializable {
    @Serial private static final long serialVersionUID = 1L;
    @Id(keyType = KeyType.Auto) private Long id;
    private String name;
    private String remark;
    private String rewardJson;
    private Integer exchangeMode;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss", timezone = "GMT+8")
    private Date exchangeStart;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss", timezone = "GMT+8")
    private Date exchangeEnd;
    private Integer sponsorPrice;
    private Integer enabled;
    private String createBy;
    private Date createTime;
    private Date updateTime;
}
