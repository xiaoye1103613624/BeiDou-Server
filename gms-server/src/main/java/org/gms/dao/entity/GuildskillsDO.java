package org.gms.dao.entity;

import com.mybatisflex.annotation.Id;
import com.mybatisflex.annotation.Table;
import java.io.Serializable;
import java.io.Serial;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 公会技能实体（197 TMS280 guildskills 移植，2026-12-01）。
 * 对应 197 MapleGuildSkill：skillID/level/timestamp/purchaser/activator，
 * 外加复合主键 guildid（对应 197 MapleGuild.guildSkills 的外层 key）。
 * 表结构见 V1.11.34__guild_skills.sql + V1.11.40__guildskills_activator.sql。
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Table("guildskills")
public class GuildskillsDO implements Serializable {
    @Serial
    private static final long serialVersionUID = 1L;

    @Id
    private Integer guildid;
    @Id
    private Integer skillid;
    private Byte level;
    private Long timestamp;
    private String purchaser;
    private String activator;
}
