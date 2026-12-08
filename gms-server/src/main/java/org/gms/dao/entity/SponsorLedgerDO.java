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
 * SponsorLedgerDO
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Table("xy_sponsor_ledger")
public class SponsorLedgerDO implements Serializable {
    @Serial private static final long serialVersionUID = 1L;
    @Id(keyType = KeyType.Auto) private Long id;
    private Integer accountId;
    private String accountName;
    private Integer characterId;
    private String characterName;
    private Integer amount;
    private Integer balanceAfter;
    private String source;
    private String refId;
    private Date createTime;
}
