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
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

/**
 * 从客户端本地 .img 提取图标 PNG（进程内 orange-wz 解析库）。
 * <p>
 * 服务端 wz/*.img.xml 只有 canvas 宽高、没有像素，真正像素在客户端加密 .img 里。
 * 本服务内嵌 orange-wz 解析核心（org.gms.wzparser），直接解析 .img 提 PNG，
 * 落到 {@link SharedIconFiles} 的 game-assets 单份存储。密钥版本由
 * {@code gms.assets.img-key-spec} 配置（GMS/CMS/LATEST/AUTO，默认 AUTO 自动探测）。
 * <p>
 * 节点路径（2026-11-23 对 live 客户端实测）：
 * <ul>
 *   <li>skill：{@code Data/Skill/{jobId}.img} → {@code skill/<skillId>/icon}</li>
 *   <li>mob：{@code Data/Mob/{id}.img} → {@code stand/0}（回退 move/0）</li>
 *   <li>npc：{@code Data/Npc/{id}.img} → {@code stand/0}</li>
 * </ul>
 * 失败（无路径 / 解析失败 / 节点缺失）返回 empty，由 AssetService 回退 maplestory.io / 小册子。
 */
@Slf4j
@Service
public class PoseFrameExtractService {
    @Value("${gms.assets.img-key-spec:AUTO}")
    private String keySpecRaw;

    private ImgPngExtractor.KeySpec keySpec() {
        return ImgPngExtractor.KeySpec.parse(keySpecRaw);
    }

    /** 技能图标：job=skillId/10000，img=Skill/{job}.img，节点 skill/<id>/icon。 */
    public Optional<byte[]> ensureSkillIconBytes(int skillId, boolean force) {
        if (skillId <= 0) {
            return Optional.empty();
        }
        if (!force) {
            Optional<byte[]> cached = SharedIconFiles.readPng("skill", skillId);
            if (cached.isPresent()) {
                return cached;
            }
        }
        int jobId = skillId / 10000;
        Optional<Path> img = resolveCategoryImg("Skill", jobId, 3, 4);
        if (img.isEmpty()) {
            return Optional.empty();
        }
        List<String> nodes = new ArrayList<>();
        String idStr = String.valueOf(skillId);
        nodes.add("skill/" + idStr + "/icon");
        nodes.add("skill/" + String.format(Locale.ROOT, "%07d", skillId) + "/icon");
        nodes.add(idStr + "/icon");
        for (String node : nodes) {
            Optional<byte[]> bytes = ImgPngExtractor.extract(img.get(), node, keySpec());
            if (bytes.isPresent()) {
                SharedIconFiles.writePng("skill", skillId, bytes.get());
                log.info(I18nUtil.getLogMessage("PoseFrameExtract.dump.ok"), node, skillId);
                return bytes;
            }
        }
        return Optional.empty();
    }

    /** 怪物图标：img=Mob/{id}.img，节点 stand/0（回退 move/0、0）。 */
    public Optional<byte[]> ensureMobIconBytes(int mobId, boolean force) {
        return ensureActionIcon("mob", "Mob", mobId, force);
    }

    /** NPC 图标：img=Npc/{id}.img，节点 stand/0（回退 0）。 */
    public Optional<byte[]> ensureNpcIconBytes(int npcId, boolean force) {
        return ensureActionIcon("npc", "Npc", npcId, force);
    }

    private Optional<byte[]> ensureActionIcon(String cat, String dir, int id, boolean force) {
        if (id <= 0) {
            return Optional.empty();
        }
        if (!force) {
            Optional<byte[]> cached = SharedIconFiles.readPng(cat, id);
            if (cached.isPresent()) {
                return cached;
            }
        }
        Optional<Path> img = resolveCategoryImg(dir, id, 8, 7);
        if (img.isEmpty()) {
            return Optional.empty();
        }
        for (String node : new String[]{"stand/0", "move/0", "0"}) {
            Optional<byte[]> bytes = ImgPngExtractor.extract(img.get(), node, keySpec());
            if (bytes.isPresent()) {
                SharedIconFiles.writePng(cat, id, bytes.get());
                log.info(I18nUtil.getLogMessage("PoseFrameExtract.dump.ok"), node, id);
                return bytes;
            }
        }
        return Optional.empty();
    }

    /** 在客户端 Data 下定位 {dir}/{id}.img，兼容多种零填充宽度与「配到客户端根」。 */
    private Optional<Path> resolveCategoryImg(String dir, int id, int... widths) {
        Optional<Path> data = ClientDataPath.resolve();
        if (data.isEmpty()) {
            return Optional.empty();
        }
        Path base = data.get();
        Path dirPath = base.resolve(dir);
        if (!Files.isDirectory(dirPath)) {
            dirPath = base.resolve("Data").resolve(dir);
            if (!Files.isDirectory(dirPath)) {
                return Optional.empty();
            }
        }
        List<String> names = new ArrayList<>();
        for (int w : widths) {
            names.add(String.format(Locale.ROOT, "%0" + w + "d", id) + ".img");
        }
        names.add(id + ".img");
        for (String name : names) {
            Path p = dirPath.resolve(name);
            if (Files.isRegularFile(p)) {
                return Optional.of(p);
            }
        }
        return Optional.empty();
    }
}
