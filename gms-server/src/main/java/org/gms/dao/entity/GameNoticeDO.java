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

/** 游戏助手公告（2026-12-20）：web 管理维护，客户端倒序查询最近 N 条。 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Table("game_notice")
public class GameNoticeDO implements Serializable {
    @Serial
    private static final long serialVersionUID = 1L;

    @Id(keyType = KeyType.Auto)
    private Long id;
    private String title;
    private String content;
    private String noticeType;
    private Date publishTime;
    private Integer sortOrder;
    private Integer enabled;
    private Date createTime;
    private Date updateTime;
}
