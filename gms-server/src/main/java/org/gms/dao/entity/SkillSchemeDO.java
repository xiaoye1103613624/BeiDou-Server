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
 * 技改方案头。
 * kind=CLIENT_BASELINE 表示第一版（客户端版本，只读）；EDITABLE 为复制出的可编辑副本。
 * EDITABLE.baseline_id 恒指向第一版，所有 diff / 覆盖包都相对第一版。
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Table("skill_scheme")
public class SkillSchemeDO implements Serializable {
    @Serial
    private static final long serialVersionUID = 1L;

    @Id(keyType = KeyType.Auto)
    private Long id;
    private String name;
    /** CLIENT_BASELINE / EDITABLE */
    private String kind;
    private Long baselineId;
    private Long parentId;
    private Integer active;
    /** 1=只读（客户端版本），拒 updateEntry */
    private Integer locked;
    private String sourceDir;
    /** 基线内容校验和；重初始化后供副本提示语义漂移 */
    private String contentHash;
    private String remark;
    private Date createTime;
    private Date updateTime;

    public boolean isBaseline() {
        return "CLIENT_BASELINE".equals(kind);
    }
}
