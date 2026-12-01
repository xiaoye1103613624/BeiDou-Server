package org.gms.dao.mapper;

import com.mybatisflex.core.BaseMapper;
import org.gms.dao.entity.GuildskillsDO;

/**
 * 公会技能映射层（197 TMS280 guildskills 移植，2026-12-01）。
 * 读写范式：SELECT/DELETE/INSERT 全量覆盖（对齐 197 MapleGuild.java:214/486-502）。
 */
public interface GuildskillsMapper extends BaseMapper<GuildskillsDO> {

}
