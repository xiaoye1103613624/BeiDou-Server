package org.gms.service;

import com.mybatisflex.core.query.QueryWrapper;
import lombok.AllArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.gms.dao.entity.SetItemDO;
import org.gms.dao.mapper.SetItemMapper;
import org.gms.server.setitem.SetItemManager;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Date;
import java.util.List;

import static org.gms.dao.entity.table.SetItemDOTableDef.SET_ITEM_D_O;

/**
 * 套装配置服务 — s9 精简版（2026-11-18），照 xy 分支 SetItemService 的 CRUD/reload 骨架，
 * 去掉依赖 combat.stat 的 preview/wzImport/meta 接口（s9 无该框架）。
 * web 改库后调 reload() 即时刷新服务端缓存并广播在线玩家。
 */
@Service
@AllArgsConstructor
@Slf4j
public class SetItemService {
    private final SetItemMapper setItemMapper;

    public List<SetItemDO> listAll() {
        QueryWrapper qw = QueryWrapper.create()
                .orderBy(SET_ITEM_D_O.SORT_ORDER.asc(), SET_ITEM_D_O.SET_ID.asc());
        return setItemMapper.selectListByQuery(qw);
    }

    public SetItemDO getBySetId(int setId) {
        return setItemMapper.selectOneByQuery(
                QueryWrapper.create().where(SET_ITEM_D_O.SET_ID.eq(setId)));
    }

    @Transactional(rollbackFor = Exception.class)
    public void save(SetItemDO dto) {
        if (dto == null || dto.getSetId() == null || dto.getSetId() <= 0) {
            throw new IllegalArgumentException("setId must be positive");
        }
        // Upsert by set_id：web 保存可能不带主键
        if (dto.getId() == null) {
            SetItemDO existing = getBySetId(dto.getSetId());
            if (existing != null) dto.setId(existing.getId());
        }
        dto.setUpdateTime(new Date());
        if (dto.getId() == null) {
            if (dto.getCreateTime() == null) dto.setCreateTime(new Date());
            setItemMapper.insert(dto);
        } else {
            setItemMapper.update(dto);
        }
        // 写库后立即热更缓存 + 广播在线玩家
        reload();
    }

    @Transactional(rollbackFor = Exception.class)
    public void delete(Long id) {
        if (id != null) {
            setItemMapper.deleteById(id);
            reload();
        }
    }

    /** 热重载：全量重读 xy_set_item → 原子替换缓存 → 广播在线玩家。 */
    public void reload() {
        SetItemManager.reload();
    }
}
