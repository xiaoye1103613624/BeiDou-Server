package org.gms.dao.mapper;

import com.mybatisflex.core.BaseMapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Update;
import org.gms.dao.entity.XyCashShopItemDO;

import java.util.Collection;

public interface XyCashShopItemMapper extends BaseMapper<XyCashShopItemDO> {

    /**
     * 批量回填商品图标 URL（统一资源管理：icon_url 指向 game-assets 单份存储）。
     * <p>
     * URL 由 item_id 确定：{@code /game-assets/item/<id>.png}，故用 SQL CONCAT 一次更新整批，
     * 避免逐条 update。只回填 icon_url 为空的 id，不覆盖已有 URL（幂等）。
     * 入参 ids 由 Java 侧按 SharedIconFiles.pngExists 过滤过（只有本地确有 PNG 才回填）。
     *
     * @return 实际更新行数
     */
    @Update({"<script>",
            "UPDATE xy_cashshop_item SET icon_url = CONCAT('/game-assets/item/', item_id, '.png'), updated_at = NOW()",
            "WHERE (icon_url IS NULL OR icon_url = '')",
            "AND item_id IN",
            "<foreach collection='ids' item='id' open='(' separator=',' close=')'>#{id}</foreach>",
            "</script>"})
    int backfillIconUrl(@Param("ids") Collection<Integer> ids);
}
