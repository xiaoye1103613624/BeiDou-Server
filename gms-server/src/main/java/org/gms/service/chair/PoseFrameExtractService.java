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
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;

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
 * 2026-12-07 修复（orange-wz 实测 9300572/78/81）：mob/npc 有两类隐藏坑——
 * ① 复刻怪自身 img 只有 {@code info}，像素在 {@code info.link} 指向的基怪里（须跟随，含防环）；
 * ② 飞行怪动作节点是 {@code fly/0}，不在原白名单。故动作节点改为
 * 「白名单优先(stand/move/fly/0) + LIST 子节点动态兜底」，并跟随 link 链。
 * 失败（无路径 / 解析失败 / 节点缺失）返回 empty，由 AssetService 回退 maplestory.io / 小册子。
 */
@Slf4j
@Service
public class PoseFrameExtractService {
    /** link 链最大跳数，防 A→B→A 死循环。 */
    private static final int MAX_LINK_HOPS = 5;
    /** 动作节点白名单；命中后不足再走 LIST 动态兜底。 */
    private static final List<String> ACTION_FRAMES = List.of("stand/0", "move/0", "fly/0", "0");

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

    /** 怪物图标：img=Mob/{id}.img，跟随 info.link 后取 stand/0（回退 move/0、fly/0、0）。 */
    public Optional<byte[]> ensureMobIconBytes(int mobId, boolean force) {
        return ensureActionIcon("mob", "Mob", mobId, force);
    }

    /** NPC 图标：img=Npc/{id}.img，跟随 info.link 后取 stand/0（回退 0）。 */
    public Optional<byte[]> ensureNpcIconBytes(int npcId, boolean force) {
        return ensureActionIcon("npc", "Npc", npcId, force);
    }

    /**
     * mob/npc 通用动作图标提取：解析自身 img → 若只有 info 则跟随 info.link 链 →
     * 白名单动作节点 + LIST 动态兜底。落盘仍以“请求 id”为键，link 只用于找像素。
     */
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
        Set<Integer> visited = new LinkedHashSet<>();
        Path current = img.get();
        int currentId = id;
        for (int hop = 0; hop <= MAX_LINK_HOPS && current != null; hop++) {
            if (!visited.add(currentId)) {
                break; // 成环，停止跟随
            }
            Optional<byte[]> bytes = extractActionFrame(current, cat, id);
            if (bytes.isPresent()) {
                return bytes;
            }
            Optional<Integer> linkId = readLinkId(current, currentId);
            if (linkId.isEmpty() || visited.contains(linkId.get())) {
                break;
            }
            currentId = linkId.get();
            current = resolveCategoryImg(dir, currentId, 8, 7).orElse(null);
        }
        return Optional.empty();
    }

    /** 从单个 img 尝试动作帧：白名单优先，再 LIST 动态兜底。 */
    private Optional<byte[]> extractActionFrame(Path img, String cat, int targetId) {
        for (String frame : ACTION_FRAMES) {
            Optional<byte[]> bytes = ImgPngExtractor.extract(img, frame, keySpec());
            if (bytes.isPresent()) {
                write(cat, targetId, frame, bytes.get());
                return bytes;
            }
        }
        // 动态兜底：根节点下第一个 LIST_PROPERTY 动作节点（排除 info），取其 0 帧。
        for (String action : ImgPngExtractor.listChildNames(img, "", keySpec())) {
            if ("info".equals(action)) {
                continue;
            }
            Optional<byte[]> bytes = ImgPngExtractor.extract(img, action + "/0", keySpec());
            if (bytes.isPresent()) {
                write(cat, targetId, action + "/0", bytes.get());
                return bytes;
            }
        }
        return Optional.empty();
    }

    /** 读 info/link 字符串并转 int；非数字/absent 返回 empty。 */
    private Optional<Integer> readLinkId(Path img, int fallbackId) {
        Optional<String> link = ImgPngExtractor.readString(img, "info/link", keySpec());
        if (link.isEmpty()) {
            return Optional.empty();
        }
        try {
            int id = Integer.parseInt(link.get().trim());
            return id > 0 && id != fallbackId ? Optional.of(id) : Optional.empty();
        } catch (NumberFormatException e) {
            return Optional.empty();
        }
    }

    private void write(String cat, int id, String node, byte[] bytes) {
        SharedIconFiles.writePng(cat, id, bytes);
        log.info(I18nUtil.getLogMessage("PoseFrameExtract.dump.ok"), node, id);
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
