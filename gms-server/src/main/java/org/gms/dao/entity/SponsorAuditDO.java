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
 * SponsorAuditDO
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Table("xy_sponsor_audit")
public class SponsorAuditDO implements Serializable {
    @Serial private static final long serialVersionUID = 1L;
    @Id(keyType = KeyType.Auto) private Long id;
    private Integer accountId;
    private String accountName;
    private Integer characterId;
    private String characterName;
    private String action;
    private Integer amount;
    private String detail;
    private String operator;
    private String ip;
    private Integer result;
    private String failReason;
    private Date createTime;
}
