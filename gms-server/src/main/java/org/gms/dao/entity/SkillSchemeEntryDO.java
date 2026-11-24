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

/** 技改方案明细：技能 × 等级 × 字段 JSON。基线与副本同结构，便于逐级 diff。 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Table("skill_scheme_entry")
public class SkillSchemeEntryDO implements Serializable {
    @Serial
    private static final long serialVersionUID = 1L;

    @Id(keyType = KeyType.Auto)
    private Long id;
    private Long schemeId;
    private Integer skillId;
    private Integer skillLevel;
    /** {damage,attackCount,mobCount,mpCon,hpCon,time,cooltime,x,y,prop,matk,watk,fixdamage,...} */
    private String fieldsJson;
    private Date createTime;
    private Date updateTime;
}
