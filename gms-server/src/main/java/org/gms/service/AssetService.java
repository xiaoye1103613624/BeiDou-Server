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
import org.gms.service.chair.ItemIconExtractService;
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
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Semaphore;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Consumer;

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
    /** 2026-12-07 用户指令：怪物图片已从客户端同步到服务端，mob 只取本地 game-assets，不再走任何远程。 */
    public static final String CATEGORY_MOB = "mob";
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
    private final ItemIconExtractService itemIconExtractService;
    private final IconForceThrottle iconForceThrottle;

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
        // 2026-12-07：mob 图标已从客户端同步到服务端 game-assets，本地取不到就不再走远程 CDN/booklet
        if (CATEGORY_MOB.equals(cat)) {
            return EnsureIconResult.empty();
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

    /**
     * 本地客户端 .img 提图（进程内 orange-wz 解析）。
     * <p>
     * 2026-12-07 起覆盖所有「客户端确有图标 canvas」的类别（orange-wz 实测）：
     * item / skill / mob / npc 走本地；map / quest 客户端无图标 canvas（搜 icon 0 命中），
     * 显式返回 empty，交由远程 provider 兜底，不假装本地覆盖。
     */
    private Optional<byte[]> extractFromLocalImg(String cat, int objectId, boolean force) {
        return switch (cat) {
            case CATEGORY_ITEM -> itemIconExtractService.ensureItemIconBytes(objectId, force);
            case CATEGORY_SKILL -> poseFrameExtractService.ensureSkillIconBytes(objectId, force);
            case "mob" -> poseFrameExtractService.ensureMobIconBytes(objectId, force);
            case "npc" -> poseFrameExtractService.ensureNpcIconBytes(objectId, force);
            // map / quest：客户端 Data 内无图标 canvas，无本地源
            case "map", "quest" -> Optional.empty();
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
        // 2026-12-07：mob 只取本地（已同步），无本地图直接 none，不再下发 CDN URL
        if (CATEGORY_MOB.equals(cat)) {
            return IconResolveRtnDTO.builder()
                    .category(cat)
                    .id(objectId)
                    .url("")
                    .cdnUrl("")
                    .local(false)
                    .source(SOURCE_NONE)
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
        // 2026-12-08：force 强刷服务端节流（同 key 5 分钟内仅一次真实重拉）。
        // 被节流时不触发提图/CDN；本地已有则直接返回本地，否则返回 throttled 空结果。
        if (force && !iconForceThrottle.allow(cat, objectId)) {
            boolean local = SharedIconFiles.pngExists(cat, objectId);
            return IconCacheRtnDTO.builder()
                    .category(cat)
                    .id(objectId)
                    .cached(local)
                    .url(local ? SharedIconFiles.webUrl(cat, objectId) : "")
                    .source(local ? SOURCE_LOCAL : SOURCE_NONE)
                    .message("throttled (force within 5min)")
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
        return ensure(req, null);
    }

    /**
     * 批量补齐；有界并发处理 id（本地 .img 解析 / 远程 provider 均线程安全）。
     *
     * @param progress 可选进度回调（done/requested），供异步任务上报；null 表示同步调用不需要
     */
    public AssetEnsureRtnDTO ensure(AssetEnsureReqDTO req, Consumer<int[]> progress) {
        long started = System.currentTimeMillis();
        AssetEnsureReqDTO body = req == null ? new AssetEnsureReqDTO() : req;
        String cat = SharedIconFiles.normalizeCategory(body.getCategory());
        boolean force = Boolean.TRUE.equals(body.getForce());
        List<Integer> ids = resolveEnsureIds(cat, body);
        int total = ids.size();

        AtomicInteger cached = new AtomicInteger();
        AtomicInteger skipped = new AtomicInteger();
        AtomicInteger failed = new AtomicInteger();
        // 本地确有 PNG 的 id：批量回填 xy_cashshop_item.icon_url（单份存储，幂等）
        Set<Integer> idsWithLocalPng = java.util.Collections.synchronizedSet(new LinkedHashSet<>());
        List<IconCacheRtnDTO> details = java.util.Collections.synchronizedList(new ArrayList<>());

        // 有界并发：默认 min(CPU, 8)，避免大量 id × 15s 超时把线程打满。
        int parallelism = Math.max(1, Math.min(Runtime.getRuntime().availableProcessors(), 8));
        ExecutorService pool = Executors.newFixedThreadPool(parallelism, r -> {
            Thread t = new Thread(r, "asset-ensure-worker");
            t.setDaemon(true);
            return t;
        });
        Semaphore gate = new Semaphore(parallelism);
        AtomicInteger done = new AtomicInteger();
        try {
            List<CompletableFuture<Void>> futures = new ArrayList<>();
            for (Integer id : ids) {
                gate.acquire();
                futures.add(CompletableFuture.runAsync(() -> {
                    try {
                        processOne(cat, id, force, idsWithLocalPng, details, cached, skipped, failed);
                    } finally {
                        int d = done.incrementAndGet();
                        gate.release();
                        if (progress != null) {
                            progress.accept(new int[]{d, total});
                        }
                    }
                }, pool));
            }
            CompletableFuture.allOf(futures.toArray(new CompletableFuture[0])).join();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        } finally {
            pool.shutdownNow();
        }

        // 批量回填 icon_url：只写本地确有 PNG 且 icon_url 为空的商品，幂等、不覆盖已有 URL。
        int iconUrlBackfilled = 0;
        if (CATEGORY_ITEM.equals(cat) && !idsWithLocalPng.isEmpty()) {
            iconUrlBackfilled = cashShopItemMapper.backfillIconUrl(new LinkedHashSet<>(idsWithLocalPng));
            if (iconUrlBackfilled > 0) {
                log.info("backfilled {} xy_cashshop_item.icon_url -> game-assets (ensure)",
                        iconUrlBackfilled);
            }
        }
        long duration = System.currentTimeMillis() - started;
        String message = String.format(Locale.ROOT,
                "category=%s force=%s requested=%d cached=%d skipped=%d failed=%d durationMs=%d",
                cat, force, total, cached.get(), skipped.get(), failed.get(), duration);
        log.info(I18nUtil.getLogMessage("Asset.ensure.done"), cat, total, cached.get(), skipped.get(), failed.get(), duration);
        return AssetEnsureRtnDTO.builder()
                .category(cat)
                .force(force)
                .requested(total)
                .cached(cached.get())
                .skipped(skipped.get())
                .failed(failed.get())
                .iconUrlBackfilled(iconUrlBackfilled)
                .durationMs(duration)
                .root(SharedIconFiles.describeRoot())
                .message(message)
                .details(new ArrayList<>(details))
                .build();
    }

    /** 单个 id 的处理（供并发调用）。 */
    private void processOne(String cat, Integer id, boolean force,
                            Set<Integer> idsWithLocalPng, List<IconCacheRtnDTO> details,
                            AtomicInteger cached, AtomicInteger skipped, AtomicInteger failed) {
        if (id == null || id <= 0) {
            skipped.incrementAndGet();
            return;
        }
        if (!force && SharedIconFiles.pngExists(cat, id)) {
            skipped.incrementAndGet();
            if (CATEGORY_ITEM.equals(cat)) {
                idsWithLocalPng.add(id);
            }
            if (details.size() < MAX_DETAIL_ROWS) {
                details.add(IconCacheRtnDTO.builder()
                        .category(cat).id(id).cached(true)
                        .url(SharedIconFiles.webUrl(cat, id))
                        .source(SOURCE_LOCAL).message("already local").build());
            }
            return;
        }
        IconCacheRtnDTO one = cacheOne(cat, id, force);
        if (one.isCached()) {
            cached.incrementAndGet();
            if (CATEGORY_ITEM.equals(cat) && SharedIconFiles.pngExists(cat, id)) {
                idsWithLocalPng.add(id);
            }
        } else {
            failed.incrementAndGet();
        }
        if (details.size() < MAX_DETAIL_ROWS) {
            details.add(one);
        }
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
