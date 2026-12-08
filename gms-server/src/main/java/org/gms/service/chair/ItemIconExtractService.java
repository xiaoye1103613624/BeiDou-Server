package org.gms.service.chair;

import lombok.extern.slf4j.Slf4j;
import org.gms.server.cashshop.ClientDataPath;
import org.gms.server.icon.SharedIconFiles;
import org.gms.util.I18nUtil;
import org.gms.wzparser.ImgPngExtractor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

/**
 * 道具/装备图标本地 .img 提取（进程内 orange-wz 解析库）。
 * <p>
 * 2026-12-07 orange-wz 实测节点（live 客户端 E:\MXD\BeiDou-Client-xy\Data）：
 * <ul>
 *   <li>消耗/现金/安装/特殊等：{@code Data/Item/<子类>/<4位前缀>.img}
 *       → {@code <8位itemid>/info/icon}（如 Item/Cash/0501.img → 05010000/info/icon）</li>
 *   <li>装备：{@code Data/Character/<部位>/<8位id>.img} → {@code info/icon}
 *       （如 Character/Weapon/01300000.img → info/icon）</li>
 * </ul>
 * map / quest 客户端无图标 canvas（orange-wz 搜 icon 0 命中），不走本地提取，
 * 由 AssetService 保留远程 provider 兜底。
 */
@Slf4j
@Service
public class ItemIconExtractService {
    private static final List<String> ITEM_SUBDIRS =
            List.of("Cash", "Consume", "Etc", "Install", "Pet", "Special");

    @Value("${gms.assets.img-key-spec:AUTO}")
    private String keySpecRaw;

    private ImgPngExtractor.KeySpec keySpec() {
        return ImgPngExtractor.KeySpec.parse(keySpecRaw);
    }

    /** 从客户端 .img 提取 item 图标字节；未命中返回 empty（由上层回退远程）。 */
    public Optional<byte[]> ensureItemIconBytes(int itemId, boolean force) {
        if (itemId <= 0) {
            return Optional.empty();
        }
        if (!force) {
            Optional<byte[]> cached = SharedIconFiles.readPng("item", itemId);
            if (cached.isPresent()) {
                return cached;
            }
        }
        Optional<Path> data = ClientDataPath.resolve();
        if (data.isEmpty()) {
            return Optional.empty();
        }
        Path root = data.get();

        // ① 装备：Data/Character/**/{8位id}.img → info/icon（递归找子目录）
        String id8 = String.format(Locale.ROOT, "%08d", itemId);
        Optional<byte[]> equip = findEquipIcon(root, id8, itemId);
        if (equip.isPresent()) {
            return equip;
        }

        // ② 普通道具：Data/Item/<子类>/<4位前缀>.img → <8位id>/info/icon
        String prefix = id8.substring(0, 4);
        String fileName = prefix + ".img";
        for (String sub : ITEM_SUBDIRS) {
            Path img = root.resolve("Item").resolve(sub).resolve(fileName);
            if (!Files.isRegularFile(img)) {
                continue;
            }
            Optional<byte[]> bytes = ImgPngExtractor.extract(img, id8 + "/info/icon", keySpec());
            if (bytes.isEmpty()) {
                bytes = ImgPngExtractor.extract(img, id8 + "/info/iconRaw", keySpec());
            }
            if (bytes.isPresent()) {
                SharedIconFiles.writePng("item", itemId, bytes.get());
                log.info(I18nUtil.getLogMessage("PoseFrameExtract.dump.ok"), id8 + "/info/icon", itemId);
                return bytes;
            }
        }
        return Optional.empty();
    }

    /** 装备：在 Data/Character 下递归找 {id8}.img，取 info/icon；最多下探 3 层。 */
    private Optional<byte[]> findEquipIcon(Path root, String id8, int itemId) {
        Path charRoot = root.resolve("Character");
        if (!Files.isDirectory(charRoot)) {
            charRoot = root.resolve("Data").resolve("Character");
        }
        if (!Files.isDirectory(charRoot)) {
            return Optional.empty();
        }
        try (var stream = Files.walk(charRoot, 3)) {
            for (Path img : stream.filter(Files::isRegularFile)
                    .filter(p -> p.getFileName().toString().equals(id8 + ".img")).toList()) {
                Optional<byte[]> bytes = ImgPngExtractor.extract(img, "info/icon", keySpec());
                if (bytes.isEmpty()) {
                    bytes = ImgPngExtractor.extract(img, "info/iconRaw", keySpec());
                }
                if (bytes.isPresent()) {
                    SharedIconFiles.writePng("item", itemId, bytes.get());
                    log.info(I18nUtil.getLogMessage("PoseFrameExtract.dump.ok"), "info/icon", itemId);
                    return bytes;
                }
            }
        } catch (Exception e) {
            log.debug("item equip icon walk {} failed: {}", itemId, e.toString());
        }
        return Optional.empty();
    }
}
