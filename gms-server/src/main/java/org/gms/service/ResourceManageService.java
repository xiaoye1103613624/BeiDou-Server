package org.gms.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.gms.dao.mapper.XyCashShopItemMapper;
import org.gms.model.dto.AssetEnsureRtnDTO;
import org.gms.model.dto.IconCacheRtnDTO;
import org.gms.model.dto.IconResolveRtnDTO;
import org.gms.server.icon.SharedIconFiles;
import org.gms.server.resource.ResourceCatalog;
import org.gms.util.I18nUtil;
import org.springframework.stereotype.Service;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * 统一资源管理门面：客户端路径与图片的「唯一维护入口」。
 * <p>
 * 职责边界：
 * <ul>
 *   <li>路径：{@link #pathInfo()} / {@link #setClientDataPath(String)} 委托
 *       {@link ClientPathService}，全局只存一份（game_config 键，JVM -D 可覆盖）；</li>
 *   <li>图片：{@link #resolve(String, int)} / {@link #ensure(String, int, boolean)} 委托
 *       {@link AssetService}，物理落盘只在 {@code static/game-assets/<规范类型>/<id>.png}；</li>
 *   <li>逻辑视图：{@link #categories(String)} / {@link #describe(String, int)} 按
 *       {@link ResourceCatalog} 提供「客户端目录 / 业务 / 规范类型」三种查看角度。</li>
 * </ul>
 * 共用资源（同一道具被装备/爆物/商店/抽奖引用）按 (规范类型, id) 单份存储：这里只查询与补齐，
 * 不按业务复制图片、不按业务写第二份 URL。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ResourceManageService {
    private final ClientPathService clientPathService;
    private final AssetService assetService;
    private final XyCashShopItemMapper cashShopItemMapper;

    // ---------- 路径：单一来源，委托 ClientPathService ----------

    /** 当前全局客户端 Data 路径信息（配置值 / 解析值 / 校验结果）。 */
    public Map<String, Object> pathInfo() {
        return clientPathService.getInfo();
    }

    /** 维护全局客户端 Data 路径；之后所有同步默认使用此路径。 */
    public Map<String, Object> setClientDataPath(String absolutePath) {
        Map<String, Object> info = clientPathService.setPath(absolutePath);
        log.info(I18nUtil.getLogMessage("Resource.clientPath.updated"), info.get("resolved"));
        return info;
    }

    /** 校验给定路径（不写入）。 */
    public Map<String, Object> validateClientDataPath(String absolutePath) {
        return clientPathService.validate(absolutePath);
    }

    /** 列出目录下的子目录（供路径选择弹窗）。 */
    public List<Map<String, Object>> listDirectories(String absolutePath) {
        return clientPathService.listDirectories(absolutePath);
    }

    /** 当前解析后的客户端 Data 根（供同步类功能读取，禁止各自解析配置）。 */
    public Optional<Path> resolveClientDataPath() {
        return clientPathService.getInfo().get("resolved") == null
                ? Optional.empty()
                : Optional.of(Path.of(String.valueOf(clientPathService.getInfo().get("resolved"))));
    }

    // ---------- 图片：唯一物理存储，委托 AssetService ----------

    /** 查询图标 URL（本地优先，CDN 兜底）。业务页只读，不各自拉图。 */
    public IconResolveRtnDTO resolve(String category, int objectId) {
        return assetService.resolve(ResourceCatalog.canonicalize(category), objectId);
    }

    /** 初始化/补齐一张图片；返回统一 URL 与来源标签。 */
    public IconCacheRtnDTO ensureOne(String category, int objectId, boolean force) {
        IconCacheRtnDTO r = assetService.cacheOne(ResourceCatalog.canonicalize(category), objectId, force);
        log.info(I18nUtil.getLogMessage("Resource.ensureOne"),
                r.getCategory(), objectId, force, r.isCached(), r.getSource());
        return r;
    }

    /** 批量初始化/补齐。 */
    public AssetEnsureRtnDTO ensure(org.gms.model.dto.AssetEnsureReqDTO req) {
        return assetService.ensure(req);
    }

    /**
     * 仅绑定本地已存在的图片 URL（提升 legacy → 检查 game-assets → 返回 webUrl）。
     * 批量客户端同步专用：绝不触发 CDN 下载，避免上万 id 冲击远程源。
     * target 为空/无本地图时返回 false，不修改 target。
     */
    public boolean bindLocalIconOnly(String category, int objectId,
                                     org.gms.dao.entity.XyCashShopItemDO target) {
        if (target == null) {
            return false;
        }
        String cat = org.gms.server.resource.ResourceCatalog.canonicalize(category);
        SharedIconFiles.promoteLegacyIfPresent(cat, objectId);
        if (SharedIconFiles.pngExists(cat, objectId)) {
            target.setIconUrl(SharedIconFiles.webUrl(cat, objectId));
            return true;
        }
        return false;
    }

    /**
     * 批量回填商品 icon_url：对「本地确有 PNG」且「icon_url 为空」的 id，
     * 一次 SQL 写成 /game-assets/item/<id>.png（单份存储，幂等）。
     *
     * @param ids 候选 id（通常来自商品表）；内部按本地 PNG 是否存在过滤
     * @return 实际回填行数
     */
    public int backfillItemIconUrls(Collection<Integer> ids) {
        if (ids == null || ids.isEmpty()) {
            return 0;
        }
        List<Integer> hasLocalPng = new ArrayList<>();
        for (Integer id : ids) {
            if (id != null && id > 0 && SharedIconFiles.pngExists("item", id)) {
                hasLocalPng.add(id);
            }
        }
        if (hasLocalPng.isEmpty()) {
            return 0;
        }
        int rows = cashShopItemMapper.backfillIconUrl(hasLocalPng);
        if (rows > 0) {
            log.info("backfilled {} item icon_url -> game-assets (requested {} local-png {})",
                    rows, ids.size(), hasLocalPng.size());
        }
        return rows;
    }

    // ---------- 逻辑视图：规范类型 / 客户端目录 / 业务 ----------

    /** 资源类型清单。view=canonical|client|business。 */
    public List<Map<String, Object>> categories(String view) {
        return ResourceCatalog.listView(view);
    }

    /**
     * 描述一个资源的共用关系：规范类型、别名、客户端目录、引用它的业务、物理 URL。
     * 用于回答「这个道具被哪些业务用到」——通过类型反查，而非按业务复制资源。
     */
    public Map<String, Object> describe(String category, int objectId) {
        String canonical = ResourceCatalog.canonicalize(category);
        ResourceCatalog def = ResourceCatalog.byId(canonical);
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("category", canonical);
        m.put("objectId", objectId);
        m.put("aliases", def == null ? List.of() : def.aliases());
        m.put("clientDirs", def == null ? List.of() : def.clientDirs());
        m.put("businesses", def == null ? List.of() : def.businesses());
        m.put("localExists", SharedIconFiles.pngExists(canonical, objectId));
        m.put("url", SharedIconFiles.webUrl(canonical, objectId));
        return m;
    }

    /** 资源中心概览：统一根、客户端路径、Providers。 */
    public Map<String, Object> info() {
        org.gms.model.dto.AssetInfoRtnDTO assetInfo = assetService.info();
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("root", assetInfo.getRoot());
        m.put("legacyItemIconsDir", assetInfo.getLegacyItemIconsDir());
        m.put("clientDataConfigured", assetInfo.isClientDataConfigured());
        m.put("clientDataPath", resolveClientDataPath().map(Path::toString).orElse(""));
        m.put("providers", assetInfo.getProviders());
        return m;
    }
}
