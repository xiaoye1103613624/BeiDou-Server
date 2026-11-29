package org.gms.dao.entity;

import com.mybatisflex.annotation.Id;
import com.mybatisflex.annotation.KeyType;
import com.mybatisflex.annotation.Table;
import java.io.Serializable;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import java.io.Serial;

/**
 * 角色天赋等级实体（2026-11-29 天赋系统）。
 * 一条记录 = 某角色某天赋的当前等级。UNIQUE(characterid, talentid)。
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Table("talent")
public class TalentDO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Id(keyType = KeyType.Auto)
    private Integer id;

    private Integer characterid;

    private Integer talentid;

    private Integer level;
}
