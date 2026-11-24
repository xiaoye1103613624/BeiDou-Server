package org.gms.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.gms.dao.entity.XyCashShopItemDO;
import org.gms.dao.mapper.XyCashShopItemMapper;
import org.gms.model.dto.AssetEnsureReqDTO;
import org.gms.model.dto.AssetEnsureRtnDTO;
import org.gms.model.dto.AssetInfoRtnDTO;
import org.gms.model.dto.IconCacheRtnDTO;
import org.gms.model.dto.IconResolveRtnDTO;
import org.gms.server.cashshop.ClientDataPath;
import org.gms.server.cashshop.ItemIconFiles;
import org.gms.server.icon.SharedIconFiles;
import org.gms.service.asset.BookletIconProvider;
import org.gms.service.asset.IconProvider;
import org.gms.service.asset.MapleStoryIoIconProvider;
import org.gms.service.chair.PoseFrameExtractService;
import org.gms.util.I18nUtil;
import org.springframework.stereotype.Service;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;

/**
 * Unified admin-UI game asset resolve/cache.
 * <p>
 * Chain: local {@code game-assets} (+ promote legacy item-icons) → optional client PNG dirs
 * → remote {@link IconProvider}s (CDN then booklet) → write only under {@code game-assets}.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AssetService {
    public static final String CATEGORY_ITEM = "item";
    public static final String CATEGORY_SKILL = "skill";
    public static final String SOURCE_LOCAL = "local";
    public static final String SOURCE_CDN = "cdn";
    public static final String SOURCE_BOOKLET = "booklet";
    public static final String SOURCE_CLIENT = "client";
    public static final String SOURCE_NONE = "none";

    private static final int MAX_DETAIL_ROWS = 200;
    private static final int MAX_RANGE_SIZE = 5000;

    private final List<IconProvider> iconProviders;
    private final MapleStoryIoIconProvider mapleStoryIoIconProvider;
    private final BookletIconProvider bookletIconProvider;
    private final XyCashShopItemMapper cashShopItemMapper;
    private final PoseFrameExtractService poseFrameExtractService;

    public Optional<byte[]> ensureItemIconBytes(int itemId, boolean force) {
        return ensureIconBytes(CATEGORY_ITEM, itemId, force);
    }

    public Optional<byte[]> ensureIconBytes(String category, int objectId, boolean force) {
        return ensureIconBytesWithSource(category, objectId, force).bytes();
    }

    /**
     * 统一补图标并带回 source 标签（local / client / cdn / booklet / none）。
     * skill：本地 → DumpPoseFrame 抽客户端 Skill.img/icon → CDN → booklet。
     */
    public EnsureIconResult ensureIconBytesWithSource(String category, int objectId, boolean force) {
        if (objectId <= 0) {
            return EnsureIconResult.empty();
        }
        String cat = SharedIconFiles.normalizeCategory(category);
        if (!force) {
            SharedIconFiles.promoteLegacyIfPresent(cat, objectId);
            Optional<byte[]> cached = SharedIconFiles.readPng(cat, objectId);
            if (cached.isPresent()) {
                return new EnsureIconResult(cached, SOURCE_LOCAL);
            }
            Optional<byte[]> fromClientPng = tryCopyClientPng(cat, objectId);
            if (fromClientPng.isPresent()) {
                return new EnsureIconResult(fromClientPng, SOURCE_CLIENT);
            }
        }
        // 本地客户端 .img 优先（像素在加密 img 里，服务端 wz XML 只有宽高）：
        // 先用 orange-wz DumpPoseFrame 抽图，落 game-assets 单份存储；失败才走远程 provider。
        Optional<byte[]> fromLocalImg = extractFromLocalImg(cat, objectId, force);
        if (fromLocalImg.isPresent()) {
            return new EnsureIconResult(fromLocalImg, SOURCE_CLIENT);
        }
        for (IconProvider provider : iconProviders) {
            if (provider == null || !provider.enabled()) {
                continue;
            }
            Optional<byte[]> downloaded = provider.fetchPng(cat, objectId);
            if (downloaded.isPresent() && SharedIconFiles.writePng(cat, objectId, downloaded.get())) {
                log.debug(I18nUtil.getLogMessage("GameIcon.cache.ok"), cat, objectId);
                String src = "cdn".equals(provider.name()) ? SOURCE_CDN
                        : ("booklet".equals(provider.name()) ? SOURCE_BOOKLET : provider.name());
                return new EnsureIconResult(downloaded, src);
            }
        }
        Optional<byte[]> leftover = SharedIconFiles.readPng(cat, objectId);
        if (leftover.isPresent()) {
            return new EnsureIconResult(leftover, SOURCE_LOCAL);
        }
        return EnsureIconResult.empty();
    }

    /** 本地客户端 img 提图：skill/mob/npc 走 DumpPoseFrame，其它分类无此能力。 */
    private Optional<byte[]> extractFromLocalImg(String cat, int objectId, boolean force) {
        return switch (cat) {
            case CATEGORY_SKILL -> poseFrameExtractService.ensureSkillIconBytes(objectId, force);
            case "mob" -> poseFrameExtractService.ensureMobIconBytes(objectId, force);
            case "npc" -> poseFrameExtractService.ensureNpcIconBytes(objectId, force);
            default -> Optional.empty();
        };
    }

    /** 补图标结果：字节 + 来源标签。 */
    public record EnsureIconResult(Optional<byte[]> bytes, String source) {
        public static EnsureIconResult empty() {
            return new EnsureIconResult(Optional.empty(), SOURCE_NONE);
        }

        public boolean present() {
            return bytes != null && bytes.isPresent();
        }
    }

    /**
     * Phase-1 client extract: copy already-exported PNGs under known dirs next to ClientDataPath.
     */
    private Optional<byte[]> tryCopyClientPng(String category, int objectId) {
        if (!CATEGORY_ITEM.equals(SharedIconFiles.normalizeCategory(category))) {
            return Optional.empty();
        }
        Optional<Path> root = ClientDataPath.resolve();
        if (root.isEmpty()) {
            return Optional.empty();
        }
        Path data = root.get();
        Path[] candidates = {
                data.resolve("web_png").resolve(objectId + ".png"),
                data.getParent() != null ? data.getParent().resolve("web_png").resolve(objectId + ".png") : null,
                data.resolve("item-icons").resolve(objectId + ".png"),
        };
        for (Path src : candidates) {
            if (src == null || !Files.isRegularFile(src)) {
                continue;
            }
            try {
                byte[] bytes = Files.readAllBytes(src);
                if (SharedIconFiles.isPng(bytes) && SharedIconFiles.writePng(category, objectId, bytes)) {
                    log.info(I18nUtil.getLogMessage("Asset.client.copy"), category, objectId, src);
                    return Optional.of(bytes);
                }
            } catch (Exception e) {
                log.debug("client png copy {} failed: {}", objectId, e.toString());
            }
        }
        return Optional.empty();
    }

    public IconResolveRtnDTO resolve(String category, int objectId) {
        String cat = SharedIconFiles.normalizeCategory(category);
        if (objectId <= 0) {
            return IconResolveRtnDTO.builder()
                    .category(cat)
                    .id(objectId)
                    .url("")
                    .cdnUrl("")
                    .local(false)
                    .source(SOURCE_NONE)
                    .build();
        }
        SharedIconFiles.promoteLegacyIfPresent(cat, objectId);
        boolean local = SharedIconFiles.pngExists(cat, objectId)
                || (CATEGORY_ITEM.equals(cat) && ItemIconFiles.pngExists(objectId));
        String cdnUrl = mapleStoryIoIconProvider.buildUrl(cat, objectId);
        if (local) {
            // Prefer unified URL even if only legacy file exists (promote on next ensure).
            if (!SharedIconFiles.pngExists(cat, objectId)) {
                SharedIconFiles.promoteLegacyIfPresent(cat, objectId);
            }
            return IconResolveRtnDTO.builder()
                    .category(cat)
                    .id(objectId)
                    .url(SharedIconFiles.webUrl(cat, objectId))
                    .cdnUrl(cdnUrl)
                    .local(true)
                    .source(SOURCE_LOCAL)
                    .build();
        }
        if (!cdnUrl.isEmpty()) {
            return IconResolveRtnDTO.builder()
                    .category(cat)
                    .id(objectId)
                    .url(cdnUrl)
                    .cdnUrl(cdnUrl)
                    .local(false)
                    .source(SOURCE_CDN)
                    .build();
        }
        String bookletUrl = bookletIconProvider.buildUrl(cat, objectId);
        if (!bookletUrl.isEmpty()) {
            return IconResolveRtnDTO.builder()
                    .category(cat)
                    .id(objectId)
                    .url(bookletUrl)
                    .cdnUrl("")
                    .local(false)
                    .source(SOURCE_BOOKLET)
                    .build();
        }
        return IconResolveRtnDTO.builder()
                .category(cat)
                .id(objectId)
                .url("")
                .cdnUrl("")
                .local(false)
                .source(SOURCE_NONE)
                .build();
    }

    public IconCacheRtnDTO cacheOne(String category, int objectId, boolean force) {
        String cat = SharedIconFiles.normalizeCategory(category);
        if (objectId <= 0) {
            return IconCacheRtnDTO.builder()
                    .category(cat)
                    .id(objectId)
                    .cached(false)
                    .url("")
                    .source(SOURCE_NONE)
                    .message("invalid id")
                    .build();
        }
        if (!force && SharedIconFiles.pngExists(cat, objectId)) {
            return IconCacheRtnDTO.builder()
                    .category(cat)
                    .id(objectId)
                    .cached(true)
                    .url(SharedIconFiles.webUrl(cat, objectId))
                    .source(SOURCE_LOCAL)
                    .message("already local")
                    .build();
        }
        EnsureIconResult ensured = ensureIconBytesWithSource(cat, objectId, force);
        if (ensured.present() && SharedIconFiles.pngExists(cat, objectId)) {
            return IconCacheRtnDTO.builder()
                    .category(cat)
                    .id(objectId)
                    .cached(true)
                    .url(SharedIconFiles.webUrl(cat, objectId))
                    .source(ensured.source() == null ? SOURCE_LOCAL : ensured.source())
                    .message("cached")
                    .build();
        }
        String cdnUrl = mapleStoryIoIconProvider.buildUrl(cat, objectId);
        String bookletUrl = bookletIconProvider.buildUrl(cat, objectId);
        String fallback = !cdnUrl.isEmpty() ? cdnUrl : bookletUrl;
        return IconCacheRtnDTO.builder()
                .category(cat)
                .id(objectId)
                .cached(false)
                .url(fallback)
                .source(fallback.isEmpty() ? SOURCE_NONE
                        : (!cdnUrl.isEmpty() ? SOURCE_CDN : SOURCE_BOOKLET))
                .message("remote miss or write failed")
                .build();
    }

    public List<IconCacheRtnDTO> cacheBatch(List<IconCacheRtnDTO.IconRef> refs, boolean force) {
        List<IconCacheRtnDTO> out = new ArrayList<>();
        if (refs == null || refs.isEmpty()) {
            return out;
        }
        for (IconCacheRtnDTO.IconRef ref : refs) {
            if (ref == null || ref.getId() == null) {
                continue;
            }
            out.add(cacheOne(ref.getCategory(), ref.getId(), force));
        }
        return out;
    }

    public AssetEnsureRtnDTO ensure(AssetEnsureReqDTO req) {
        long started = System.currentTimeMillis();
        AssetEnsureReqDTO body = req == null ? new AssetEnsureReqDTO() : req;
        String cat = SharedIconFiles.normalizeCategory(body.getCategory());
        boolean force = Boolean.TRUE.equals(body.getForce());
        List<Integer> ids = resolveEnsureIds(cat, body);

        int cached = 0;
        int skipped = 0;
        int failed = 0;
        // 本地确有 PNG 的 id：批量回填 xy_cashshop_item.icon_url（单份存储，幂等）
        Set<Integer> idsWithLocalPng = new LinkedHashSet<>();
        List<IconCacheRtnDTO> details = new ArrayList<>();
        for (Integer id : ids) {
            if (id == null || id <= 0) {
                skipped++;
                continue;
            }
            if (!force && SharedIconFiles.pngExists(cat, id)) {
                skipped++;
                if (CATEGORY_ITEM.equals(cat)) {
                    idsWithLocalPng.add(id);
                }
                if (details.size() < MAX_DETAIL_ROWS) {
                    details.add(IconCacheRtnDTO.builder()
                            .category(cat)
                            .id(id)
                            .cached(true)
                            .url(SharedIconFiles.webUrl(cat, id))
                            .source(SOURCE_LOCAL)
                            .message("already local")
                            .build());
                }
                continue;
            }
            IconCacheRtnDTO one = cacheOne(cat, id, force);
            if (one.isCached()) {
                cached++;
                if (CATEGORY_ITEM.equals(cat) && SharedIconFiles.pngExists(cat, id)) {
                    idsWithLocalPng.add(id);
                }
            } else {
                failed++;
            }
            if (details.size() < MAX_DETAIL_ROWS) {
                details.add(one);
            }
        }
        // 批量回填 icon_url：只写本地确有 PNG 且 icon_url 为空的商品，幂等、不覆盖已有 URL。
        int iconUrlBackfilled = 0;
        if (CATEGORY_ITEM.equals(cat) && !idsWithLocalPng.isEmpty()) {
            iconUrlBackfilled = cashShopItemMapper.backfillIconUrl(idsWithLocalPng);
            if (iconUrlBackfilled > 0) {
                log.info("backfilled {} xy_cashshop_item.icon_url -> game-assets (ensure)",
                        iconUrlBackfilled);
            }
        }
        long duration = System.currentTimeMillis() - started;
        String message = String.format(Locale.ROOT,
                "category=%s force=%s requested=%d cached=%d skipped=%d failed=%d durationMs=%d",
                cat, force, ids.size(), cached, skipped, failed, duration);
        log.info(I18nUtil.getLogMessage("Asset.ensure.done"), cat, ids.size(), cached, skipped, failed, duration);
        return AssetEnsureRtnDTO.builder()
                .category(cat)
                .force(force)
                .requested(ids.size())
                .cached(cached)
                .skipped(skipped)
                .failed(failed)
                .iconUrlBackfilled(iconUrlBackfilled)
                .durationMs(duration)
                .root(SharedIconFiles.describeRoot())
                .message(message)
                .details(details)
                .build();
    }

    private List<Integer> resolveEnsureIds(String category, AssetEnsureReqDTO body) {
        final String cat = SharedIconFiles.normalizeCategory(category);
        Set<Integer> out = new LinkedHashSet<>();
        if (body.getIds() != null) {
            for (Integer id : body.getIds()) {
                if (id != null && id > 0) {
                    out.add(id);
                }
            }
        }
        if (out.isEmpty() && body.getIdFrom() != null && body.getIdTo() != null) {
            int from = Math.min(body.getIdFrom(), body.getIdTo());
            int to = Math.max(body.getIdFrom(), body.getIdTo());
            if (to - from + 1 > MAX_RANGE_SIZE) {
                to = from + MAX_RANGE_SIZE - 1;
            }
            for (int i = from; i <= to; i++) {
                out.add(i);
            }
        }
        if (out.isEmpty() && Boolean.TRUE.equals(body.getFromCatalog())) {
            if (CATEGORY_ITEM.equals(cat)) {
                // 商品表是 item 的权威目录
                List<XyCashShopItemDO> items = cashShopItemMapper.selectAll();
                if (items != null) {
                    for (XyCashShopItemDO item : items) {
                        if (item != null && item.getItemId() != null && item.getItemId() > 0) {
                            out.add(item.getItemId());
                        }
                    }
                }
            } else {
                // mob/npc/skill/map/quest：从服务端 WZ 资源树枚举全集（DB 只有部分集）
                out.addAll(org.gms.server.resource.ResourceIdCatalog.enumerate(cat));
            }
            // fromCatalog 可能上万 id（mob 1.1w / npc 1.8w），限制单次上限防止请求超时。
            // 显式 ids / idFrom~idTo 已在上面处理，不受此限。
            if (!out.isEmpty() && body.getIds() == null && body.getIdFrom() == null) {
                int limit = body.getLimit() == null || body.getLimit() <= 0
                        ? MAX_RANGE_SIZE : Math.min(body.getLimit(), 20000);
                if (out.size() > limit) {
                    out = new LinkedHashSet<>(new ArrayList<>(out).subList(0, limit));
                    log.info("[resource] fromCatalog {} truncated to {} ids (limit)", cat, limit);
                }
            }
        }
        return new ArrayList<>(out);
    }

    public AssetInfoRtnDTO info() {
        Optional<Path> client = ClientDataPath.resolve();
        List<AssetInfoRtnDTO.ProviderInfo> providers = new ArrayList<>();
        for (IconProvider provider : iconProviders) {
            if (provider == null) {
                continue;
            }
            providers.add(AssetInfoRtnDTO.ProviderInfo.builder()
                    .name(provider.name())
                    .enabled(provider.enabled())
                    .build());
        }
        return AssetInfoRtnDTO.builder()
                .root(SharedIconFiles.describeRoot())
                .legacyItemIconsDir(ItemIconFiles.describeIconDir())
                .clientDataConfigured(client.isPresent())
                .clientDataPath(client.map(Path::toString).orElse(""))
                .providers(providers)
                .build();
    }

    public String buildCdnUrl(String category, int objectId) {
        return mapleStoryIoIconProvider.buildUrl(category, objectId);
    }
}
