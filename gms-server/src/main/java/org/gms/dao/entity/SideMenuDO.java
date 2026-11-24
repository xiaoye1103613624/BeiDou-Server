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

/** 侧栏功能菜单 JSON 快照（DB 权威，Web 可配，revision 下发）。 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Table("xy_side_menu")
public class SideMenuDO implements Serializable {
    @Serial
    private static final long serialVersionUID = 1L;

    @Id(keyType = KeyType.Auto)
    private Long id;
    private Long revision;
    /** side_menu.json 完整快照（UTF-8）。 */
    private String jsonText;
    private String remark;
    private Date createTime;
    private Date updateTime;
}
