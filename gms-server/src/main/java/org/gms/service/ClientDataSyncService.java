package org.gms.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.gms.dao.entity.XyCashShopCategoryDO;
import org.gms.dao.entity.XyCashShopCategoryItemDO;
import org.gms.dao.entity.XyCashShopItemDO;
import org.gms.dao.mapper.XyCashShopCategoryItemMapper;
import org.gms.dao.mapper.XyCashShopCategoryMapper;
import org.gms.dao.mapper.XyCashShopItemMapper;
import org.gms.exception.BizException;
import org.gms.model.dto.WindowCashShopClientSyncReqDTO;
import org.gms.model.dto.WindowCashShopClientSyncRtnDTO;
import org.gms.model.dto.WindowCashShopIconSyncReqDTO;
import org.gms.model.dto.WindowCashShopIconSyncRtnDTO;
import org.gms.server.ItemInformationProvider;
import org.gms.server.cashshop.CashShopCatalog;
import org.gms.server.cashshop.CashShopItemNames;
import org.gms.server.cashshop.CashShopTaxonomy;
import org.gms.server.icon.SharedIconFiles;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Date;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

/**
 * 客户端 Data 同步（统一资源管理下的「查询 + 初始化」实现）。
 * <p>
 * 路径只从 {@link ResourceManageService} 取（全局单点维护），图片补齐只经
 * {@link ResourceManageService#ensureOne}（单份存储）。本服务不自己解析路径、不写第二份图片。
 * <p>
 * 行为：全量重扫（幂等）+ 增量 upsert；每 200 条分批提交，避免长事务；失败时已提交批次保留，
 * 不做整体回滚、不做断点续传——重新触发即再次全量扫描并对已存在记录去重。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ClientDataSyncService {
    private final ResourceManageService resourceManageService;
    private final XyCashShopCategoryMapper categoryMapper;
    private final XyCashShopItemMapper itemMapper;
    private final XyCashShopCategoryItemMapper categoryItemMapper;

    private static final int BATCH = 200;

    /**
     * 图标补齐：从 DB 商品表（或指定 id）取目标，统一经资源管理门面补图。
     * 不再返回「未开放」占位——底层 AssetService/SharedIconFiles 在 S9 已完整存在。
     */
    public WindowCashShopIconSyncRtnDTO syncIcons(WindowCashShopIconSyncReqDTO req) {
        final long started = System.currentTimeMillis();
        final WindowCashShopIconSyncReqDTO body = req == null ? new WindowCashShopIconSyncReqDTO() : req;
        final String mode = body.getMode() == null ? "fillEmpty" : body.getMode().trim();
        final boolean force = "force".equalsIgnoreCase(mode);

        List<Integer> ids = new ArrayList<>();
        if (body.getItemIds() != null) {
            for (Integer id : body.getItemIds()) {
                if (id != null && id > 0) {
                    ids.add(id);
                }
            }
        }
        if (ids.isEmpty()) {
            for (XyCashShopItemDO item : itemMapper.selectAll()) {
                if (item != null && item.getItemId() != null && item.getItemId() > 0) {
                    ids.add(item.getItemId());
                }
            }
        }

        int updated = 0;
        int skipped = 0;
        int failed = 0;
        String iconDir = SharedIconFiles.resolveOrCreateRoot().toString();
        for (Integer id : ids) {
            var r = resourceManageService.ensureOne("item", id, force);
            if (r.isCached()) {
                XyCashShopItemDO row = itemMapper.selectOneById(id);
                if (row != null && (force || !org.springframework.util.StringUtils.hasText(row.getIconUrl())
                        || row.getIconUrl().contains("maplestory.io"))) {
                    row.setIconUrl(SharedIconFiles.webUrl("item", id));
                    row.setUpdatedAt(new Date());
                    itemMapper.update(row);
                    updated++;
                } else {
                    skipped++;
                }
            } else {
                failed++;
            }
        }
        String message = String.format(Locale.ROOT,
                "mode=%s requested=%d updated=%d skipped=%d failed=%d durationMs=%d root=%s",
                mode, ids.size(), updated, skipped, failed, System.currentTimeMillis() - started, iconDir);
        log.info("[resource] syncIcons done: {}", message);
        return WindowCashShopIconSyncRtnDTO.builder()
                .mode(mode)
                .iconDir(iconDir)
                .requested(ids.size())
                .updated(updated)
                .skipped(skipped)
                .filesWritten(updated)
                .failed(failed)
                .message(message)
                .build();
    }

    /**
     * 从全局客户端 Data 路径扫描现金装备/道具并 upsert 到商城库；图标只补本地已有 PNG。
     */
    public WindowCashShopClientSyncRtnDTO syncFromClientData(WindowCashShopClientSyncReqDTO req) {
        final long started = System.currentTimeMillis();
        final WindowCashShopClientSyncReqDTO body = req == null ? new WindowCashShopClientSyncReqDTO() : req;
        final Path root = resourceManageService.resolveClientDataPath()
                .orElseThrow(() -> new BizException("未配置客户端 Data 路径，请到「资源中心 / 客户端路径」维护后重试"));
        final var validated = org.gms.server.cashshop.ClientDataPath.validate(root);
        if (!validated.ok()) {
            throw new BizException("客户端 Data 路径无效: " + validated.message());
        }
        if (!Files.isDirectory(root.resolve("Character")) && !Files.isDirectory(root.resolve("Item"))) {
            throw new BizException("路径看起来不是客户端 Data 根目录（缺少 Character/ 与 Item/）");
        }
        final boolean fillIcons = body.getFillIcons() == null || Boolean.TRUE.equals(body.getFillIcons());
        final boolean cashOnly = body.getCashOnly() == null || Boolean.TRUE.equals(body.getCashOnly());
        final int defaultPrice = body.getDefaultPrice() == null ? 0 : Math.max(0, body.getDefaultPrice());

        log.info("[resource] syncFromClientData start path={} cashOnly={} fillIcons={}", root, cashOnly, fillIcons);
        // 坐骑二级分类在 ensureAutoCategory 内按需创建并挂 11:0，无需预置整棵树
        final Set<Integer> scannedIds = scanClientItemIds(root, cashOnly);
        log.info("[resource] scan done: {} candidate ids", scannedIds.size());

        final Map<String, Integer> bucketToCategoryId = new HashMap<>();
        final Map<Integer, XyCashShopItemDO> existingItems = new HashMap<>();
        for (XyCashShopItemDO row : itemMapper.selectAll()) {
            if (row != null && row.getItemId() != null) {
                existingItems.put(row.getItemId(), row);
            }
        }
        final Set<String> existingLinks = new HashSet<>();
        for (XyCashShopCategoryItemDO link : categoryItemMapper.selectAll()) {
            if (link != null && link.getCategoryId() != null && link.getItemId() != null) {
                existingLinks.add(link.getCategoryId() + ":" + link.getItemId());
            }
        }

        int categoriesCreated = 0;
        int categoriesUpdated = 0;
        int itemsUpserted = 0;
        int linksUpserted = 0;
        int iconsFilled = 0;
        int skipped = 0;
        int processed = 0;
        final List<XyCashShopItemDO> pendingInserts = new ArrayList<>();
        final List<XyCashShopItemDO> pendingUpdates = new ArrayList<>();
        final List<XyCashShopCategoryItemDO> pendingLinks = new ArrayList<>();
        final ItemInformationProvider ii = ItemInformationProvider.getInstance();

        for (Integer itemId : scannedIds) {
            processed++;
            if (processed % 2000 == 0) {
                log.info("[resource] sync progress {}/{} upserted={} links={} skipped={}",
                        processed, scannedIds.size(), itemsUpserted, linksUpserted, skipped);
            }
            if (itemId == null || itemId <= 0) {
                skipped++;
                continue;
            }
            if (itemId / 1000000 != 1 && !ii.itemExists(itemId)) {
                skipped++;
                continue;
            }
            final String name = CashShopItemNames.resolve(itemId, null);
            if (name == null || name.isBlank()) {
                skipped++;
                continue;
            }
            final CashShopTaxonomy.Bucket bucket = CashShopTaxonomy.forItemId(itemId);
            Integer categoryId = bucketToCategoryId.get(bucket.key());
            if (categoryId == null) {
                XyCashShopCategoryDO cat = ensureAutoCategory(bucket);
                categoryId = cat.getId();
                bucketToCategoryId.put(bucket.key(), categoryId);
                if ("client-sync".equals(cat.getRemark())) {
                    categoriesCreated++;
                } else {
                    categoriesUpdated++;
                }
            }

            XyCashShopItemDO existing = existingItems.get(itemId);
            if (existing == null) {
                final int price = CashShopTaxonomy.isMountCatalogItem(itemId)
                        ? CashShopTaxonomy.mountDefaultPrice(itemId) : defaultPrice;
                existing = XyCashShopItemDO.builder()
                        .itemId(itemId)
                        .price(price)
                        .count(1)
                        .period(0)
                        .gender(CashShopTaxonomy.isMountCatalogItem(itemId) ? 2 : 0)
                        .name(name)
                        .enabled(1)
                        .remark("client-sync")
                        .build();
                if (fillIcons && fillLocalIconOnly(itemId, existing)) {
                    iconsFilled++;
                }
                pendingInserts.add(existing);
                existingItems.put(itemId, existing);
                itemsUpserted++;
            } else {
                boolean dirty = false;
                if (!Objects.equals(existing.getName(), name)) {
                    existing.setName(name);
                    dirty = true;
                }
                if (fillIcons && (!org.springframework.util.StringUtils.hasText(existing.getIconUrl())
                        || existing.getIconUrl().contains("maplestory.io"))
                        && fillLocalIconOnly(itemId, existing)) {
                    iconsFilled++;
                    dirty = true;
                }
                if (dirty) {
                    pendingUpdates.add(existing);
                    itemsUpserted++;
                }
            }

            final String linkKey = categoryId + ":" + itemId;
            if (!existingLinks.contains(linkKey)) {
                pendingLinks.add(XyCashShopCategoryItemDO.builder()
                        .categoryId(categoryId)
                        .itemId(itemId)
                        .sort(linksUpserted)
                        .enabled(1)
                        .build());
                existingLinks.add(linkKey);
                linksUpserted++;
            }
            flushPending(pendingInserts, pendingUpdates, pendingLinks, false);
        }
        flushPending(pendingInserts, pendingUpdates, pendingLinks, true);

        // 批量回填 icon_url：所有商品中「本地有 PNG 且 icon_url 为空」的行，一次 SQL 补齐（幂等）。
        int iconUrlBackfilled = 0;
        if (fillIcons) {
            List<Integer> allItemIds = new ArrayList<>();
            for (XyCashShopItemDO row : itemMapper.selectAll()) {
                if (row != null && row.getItemId() != null) {
                    allItemIds.add(row.getItemId());
                }
            }
            iconUrlBackfilled = resourceManageService.backfillItemIconUrls(allItemIds);
        }

        final long durationMs = System.currentTimeMillis() - started;
        String emptyReason = null;
        if (scannedIds.isEmpty()) {
            emptyReason = cashOnly
                    ? "未扫到任何现金物品。请确认路径为客户端 Data 根（含 Character、Item/Cash）。"
                    : "未扫到任何物品文件。请确认路径为客户端 Data 根目录。";
        } else if (itemsUpserted == 0 && linksUpserted == 0) {
            emptyReason = "已扫描 " + scannedIds.size() + " 个候选，但无需新增（均已存在或无可用名称）。";
        }
        final String message = String.format(Locale.CHINA,
                "路径=%s | 扫描=%d | 新建分类=%d | 更新分类=%d | 商品upsert=%d | 关联=%d | 本地图标=%d | iconUrl回填=%d | 跳过=%d | 耗时=%dms%s",
                root, scannedIds.size(), categoriesCreated, categoriesUpdated, itemsUpserted, linksUpserted,
                iconsFilled, iconUrlBackfilled, skipped, durationMs, emptyReason != null ? " | " + emptyReason : "");
        log.info("[resource] syncFromClientData done: {}", message);
        return WindowCashShopClientSyncRtnDTO.builder()
                .clientDataPath(root.toString())
                .categoriesCreated(categoriesCreated)
                .categoriesUpdated(categoriesUpdated)
                .itemsUpserted(itemsUpserted)
                .linksUpserted(linksUpserted)
                .iconsFilled(iconsFilled)
                .iconUrlBackfilled(iconUrlBackfilled)
                .scanned(scannedIds.size())
                .skipped(skipped)
                .durationMs(durationMs)
                .emptyReason(emptyReason)
                .message(message)
                .build();
    }

    /** 本地图标补齐：只绑定 game-assets 已存在 PNG，不触发 CDN（统一经资源管理门面）。 */
    private boolean fillLocalIconOnly(int itemId, XyCashShopItemDO target) {
        return resourceManageService.bindLocalIconOnly("item", itemId, target);
    }

    /** 复用/创建自动分类（kCats 桶，坐骑二级挂 11:0）。 */
    private XyCashShopCategoryDO ensureAutoCategory(CashShopTaxonomy.Bucket bucket) {
        Integer preferredParent = null;
        if (bucket.legacyTab() == CashShopTaxonomy.MOUNT.legacyTab() && bucket.legacyCategory() > 0) {
            preferredParent = findOrCreateMountRoot();
        }
        XyCashShopCategoryDO cat = categoryMapper.selectOneByQuery(
                com.mybatisflex.core.query.QueryWrapper.create()
                        .eq("legacy_tab", bucket.legacyTab())
                        .eq("legacy_category", bucket.legacyCategory()));
        if (cat == null) {
            cat = XyCashShopCategoryDO.builder()
                    .name(bucket.name())
                    .parentId(preferredParent)
                    .sort(bucket.sort())
                    .enabled(1)
                    .clickType(org.gms.server.cashshop.CashShopClickType.SHOW_ITEMS.name())
                    .isHot(0)
                    .legacyTab(bucket.legacyTab())
                    .legacyCategory(bucket.legacyCategory())
                    .remark("client-sync")
                    .updatedAt(new Date())
                    .build();
            categoryMapper.insertSelective(cat);
        }
        return cat;
    }

    private Integer findOrCreateMountRoot() {
        XyCashShopCategoryDO root = categoryMapper.selectOneByQuery(
                com.mybatisflex.core.query.QueryWrapper.create()
                        .eq("legacy_tab", CashShopTaxonomy.MOUNT_ROOT.legacyTab())
                        .eq("legacy_category", CashShopTaxonomy.MOUNT_ROOT.legacyCategory()));
        if (root == null) {
            root = XyCashShopCategoryDO.builder()
                    .name(CashShopTaxonomy.MOUNT_ROOT.name())
                    .sort(CashShopTaxonomy.MOUNT_ROOT.sort())
                    .enabled(1)
                    .clickType(org.gms.server.cashshop.CashShopClickType.SHOW_ITEMS.name())
                    .isHot(0)
                    .legacyTab(CashShopTaxonomy.MOUNT_ROOT.legacyTab())
                    .legacyCategory(CashShopTaxonomy.MOUNT_ROOT.legacyCategory())
                    .remark("mount-root")
                    .updatedAt(new Date())
                    .build();
            categoryMapper.insertSelective(root);
        }
        return root.getId();
    }

    private void flushPending(List<XyCashShopItemDO> inserts, List<XyCashShopItemDO> updates,
                              List<XyCashShopCategoryItemDO> links, boolean force) {
        boolean doInserts = force || inserts.size() >= BATCH;
        boolean doUpdates = force || updates.size() >= BATCH;
        boolean doLinks = force || links.size() >= BATCH;
        if (doInserts && !inserts.isEmpty()) {
            for (XyCashShopItemDO row : inserts) {
                row.setUpdatedAt(new Date());
            }
            itemMapper.insertBatch(inserts);
            inserts.clear();
        }
        if (doUpdates && !updates.isEmpty()) {
            for (XyCashShopItemDO row : updates) {
                row.setUpdatedAt(new Date());
                itemMapper.update(row);
            }
            updates.clear();
        }
        if (doLinks && !links.isEmpty()) {
            for (XyCashShopCategoryItemDO row : links) {
                row.setUpdatedAt(new Date());
            }
            categoryItemMapper.insertBatch(links);
            links.clear();
        }
    }

    /** 扫描客户端 Data：Character 散图 + Item 各包（与 S10 口径一致）。 */
    private Set<Integer> scanClientItemIds(Path dataRoot, boolean cashOnly) {
        final Set<Integer> ids = new LinkedHashSet<>();
        final ItemInformationProvider ii = ItemInformationProvider.getInstance();
        final Path character = dataRoot.resolve("Character");
        if (Files.isDirectory(character)) {
            for (CashShopTaxonomy.Bucket bucket : CashShopTaxonomy.characterFolders()) {
                final Path folder = character.resolve(bucket.key());
                if (!Files.isDirectory(folder)) {
                    continue;
                }
                int added = 0;
                try (DirectoryStream<Path> stream = Files.newDirectoryStream(folder, "*.img")) {
                    for (Path file : stream) {
                        final Integer id = CashShopTaxonomy.parseImgItemId(
                                file.getFileName() != null ? file.getFileName().toString() : null);
                        if (id == null) {
                            continue;
                        }
                        if (cashOnly && !"TamingMob".equalsIgnoreCase(bucket.key())
                                && !ii.isCashEquipInFolder(bucket.key(), id)) {
                            continue;
                        }
                        if ("TamingMob".equalsIgnoreCase(bucket.key())) {
                            int type = CashShopTaxonomy.itemTypePrefix(id);
                            if (type != 190 && type != 191) {
                                continue;
                            }
                        }
                        ids.add(id);
                        added++;
                    }
                } catch (IOException e) {
                    log.warn("[resource] scan Character/{} failed: {}", bucket.key(), e.toString());
                }
                log.info("[resource] Character/{} cashOnly={} added={}", bucket.key(), cashOnly, added);
            }
        }
        final Path pet = dataRoot.resolve("Item/Pet");
        if (Files.isDirectory(pet)) {
            try (DirectoryStream<Path> stream = Files.newDirectoryStream(pet, "*.img")) {
                for (Path file : stream) {
                    final Integer id = CashShopTaxonomy.parseImgItemId(
                            file.getFileName() != null ? file.getFileName().toString() : null);
                    if (id != null) {
                        ids.add(id);
                    }
                }
            } catch (IOException e) {
                log.warn("[resource] scan Item/Pet failed: {}", e.toString());
            }
        }
        for (String sub : new String[]{"Cash", "Consume", "Etc", "Install"}) {
            if (cashOnly && !"Cash".equals(sub)) {
                continue;
            }
            final Path dir = dataRoot.resolve("Item").resolve(sub);
            if (!Files.isDirectory(dir)) {
                continue;
            }
            int packExpanded = 0;
            try (DirectoryStream<Path> stream = Files.newDirectoryStream(dir, "*.img")) {
                for (Path file : stream) {
                    final String fname = file.getFileName() != null ? file.getFileName().toString() : "";
                    if (fname.contains("_") || fname.toLowerCase(Locale.ROOT).contains("bak")) {
                        continue;
                    }
                    final Integer looseId = CashShopTaxonomy.parseImgItemId(fname);
                    if (looseId != null) {
                        ids.add(looseId);
                        continue;
                    }
                    final Integer prefix = CashShopTaxonomy.parsePackPrefix(fname);
                    if (prefix == null) {
                        continue;
                    }
                    final List<Integer> packIds = ii.listIdsInItemPack(sub, prefix);
                    ids.addAll(packIds);
                    packExpanded += packIds.size();
                }
            } catch (IOException e) {
                log.warn("[resource] scan Item/{} failed: {}", sub, e.toString());
            }
            log.info("[resource] Item/{} pack children added={}", sub, packExpanded);
        }
        // cashOnly 会跳过 Consume：仍并入坐骑道具 226*
        ids.addAll(collectMountUseIds(ii));
        return ids;
    }

    private Set<Integer> collectMountUseIds(ItemInformationProvider ii) {
        Set<Integer> out = new LinkedHashSet<>();
        for (int id : ii.getItemIdsInRange(2260000, 2269999, false)) {
            if (CashShopTaxonomy.isMountCatalogItem(id)) {
                out.add(id);
            }
        }
        return out;
    }
}
