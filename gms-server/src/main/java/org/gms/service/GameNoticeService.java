package org.gms.service;

import com.mybatisflex.core.query.QueryWrapper;
import lombok.AllArgsConstructor;
import org.gms.dao.entity.GameNoticeDO;
import org.gms.dao.mapper.GameNoticeMapper;
import org.springframework.stereotype.Service;

import java.util.List;

/** 游戏助手公告服务：web 管理 CRUD + 客户端倒序查询最近 N 条。 */
@Service
@AllArgsConstructor
public class GameNoticeService {
    private final GameNoticeMapper gameNoticeMapper;

    /** 客户端查询：置顶(sort_order>0)优先，其余按修改时间(update_time)倒序，取最近 limit 条。 */
    public List<GameNoticeDO> recent(int limit) {
        GameNoticeDO probe = new GameNoticeDO();
        probe.setEnabled(1);
        QueryWrapper qw = QueryWrapper.create(probe)
            .orderBy("sort_order", false)      // 置顶权重降序：置顶在前
            .orderBy("update_time", false);    // 非置顶按修改时间倒序
        return gameNoticeMapper.selectListByQuery(qw.limit(Math.max(1, Math.min(50, limit))));
    }

    /** 按 id 查单条（启用）。 */
    public GameNoticeDO getById(long id) {
        return gameNoticeMapper.selectOneById(id);
    }
}
