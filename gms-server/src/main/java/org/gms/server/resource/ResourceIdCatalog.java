package org.gms.server.resource;

import lombok.extern.slf4j.Slf4j;
import org.gms.provider.Data;
import org.gms.provider.DataDirectoryEntry;
import org.gms.provider.DataFileEntry;
import org.gms.provider.DataProvider;
import org.gms.provider.DataProviderFactory;
import org.gms.provider.wz.DataType;
import org.gms.provider.wz.WZFiles;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * 资源 ID 全集枚举：从服务端 WZ 资源树列出某分类的全部对象 ID。
 * <p>
 * 用途：资源中心「从目录补齐 / fromCatalog」为非 item 分类（mob/npc/skill/map/quest）提供 ID 来源。
 * <ul>
 *   <li>权威来源 = 服务端 WZ（{@code wz/} + 语言包），不是 DB——DB 里只有部分配置集或玩家运行数据；</li>
 *   <li>mob/npc：一 id 一文件（{@code 0000021.img}），列根目录文件即可；</li>
 *   <li>skill：String.wz/Skill.img 下 7 位数字节点（3~4 位是职业分组，排除）；</li>
 *   <li>map：String.wz/Map.img 三级结构（地区→分区→地图 id），递归收第 3 层数字节点；</li>
 *   <li>quest：Quest.wz/QuestInfo.img 下数字节点。</li>
 * </ul>
 * 通过 {@link DataProviderFactory} 读取（尊重语言回退与 RuntimePaths），不裸读客户端 .img。
 */
@Slf4j
public final class ResourceIdCatalog {
    private ResourceIdCatalog() {
    }

    /** 枚举某规范分类的全部 id；未知分类返回空集。 */
    public static Set<Integer> enumerate(String category) {
        String cat = ResourceCatalog.canonicalize(category);
        try {
            return switch (cat) {
                case "mob" -> enumerateImgFiles(WZFiles.MOB);
                case "npc" -> enumerateImgFiles(WZFiles.NPC);
                case "skill" -> enumerateSkillIds();
                case "map" -> enumerateMapIds();
                case "quest" -> enumerateQuestIds();
                default -> new LinkedHashSet<>();
            };
        } catch (Exception e) {
            log.warn("[resource] enumerate ids for {} failed: {}", cat, e.toString());
            return new LinkedHashSet<>();
        }
    }

    /** Mob/Npc：根目录下 {@code NNNNNNN.img} 一文件一 id。 */
    private static Set<Integer> enumerateImgFiles(WZFiles wz) {
        Set<Integer> out = new LinkedHashSet<>();
        DataProvider provider = DataProviderFactory.getDataProvider(wz);
        DataDirectoryEntry root = provider.getRoot();
        for (DataFileEntry file : root.getFiles()) {
            Integer id = parseId(file.getName().replace(".img", ""));
            if (id != null) {
                out.add(id);
            }
        }
        // 少数 WZ 把文件放在子目录（如 Mob/QuestCountGroup 之外的结构）——递归一层保险。
        for (DataDirectoryEntry dir : root.getSubdirectories()) {
            for (DataFileEntry file : dir.getFiles()) {
                Integer id = parseId(file.getName().replace(".img", ""));
                if (id != null) {
                    out.add(id);
                }
            }
        }
        log.info("[resource] enumerate {} -> {} ids", wz, out.size());
        return out;
    }

    /** 技能 id：String.wz/Skill.img 下 7 位数字节点；3~4 位职业分组排除。 */
    private static Set<Integer> enumerateSkillIds() {
        Set<Integer> out = new LinkedHashSet<>();
        DataProvider string = DataProviderFactory.getDataProvider(WZFiles.STRING);
        Data skillImg = string.getData("Skill.img");
        if (skillImg != null) {
            for (Data child : skillImg.getChildren()) {
                if (child.getType() != DataType.PROPERTY) {
                    continue; // 只认 imgdir 节点，排除 <string> 等属性
                }
                String name = child.getName();
                if (name != null && name.matches("\\d{7}")) {
                    out.add(Integer.parseInt(name));
                }
            }
        }
        // 兜底：直接遍历 Skill.wz 各职业包内 skill 子节点（与 SkillFactory.loadAllSkills 同口径）
        if (out.isEmpty()) {
            DataProvider skill = DataProviderFactory.getDataProvider(WZFiles.SKILL);
            for (DataFileEntry pack : skill.getRoot().getFiles()) {
                Data packData = skill.getData(pack.getName());
                if (packData == null) {
                    continue;
                }
                for (Data node : packData) {
                    if ("skill".equals(node.getName()) && node.getType() == DataType.PROPERTY) {
                        for (Data s : node) {
                            if (s.getType() != DataType.PROPERTY) {
                                continue;
                            }
                            Integer id = parseId(s.getName());
                            if (id != null) {
                                out.add(id);
                            }
                        }
                    }
                }
            }
        }
        log.info("[resource] enumerate skill -> {} ids", out.size());
        return out;
    }

    /**
     * 地图 id：String.wz/Map.img 结构为「地区(imgdir) → 地图id(imgdir) → 若干 string 属性」，
     * 即数字 id 在第 2 层；有的语言包会多套一层。这里递归收集所有「纯数字且位于 string 属性父级」
     * 的 imgdir 节点名，兼容 2~3 层。
     */
    private static Set<Integer> enumerateMapIds() {
        Set<Integer> out = new LinkedHashSet<>();
        DataProvider string = DataProviderFactory.getDataProvider(WZFiles.STRING);
        Data mapImg = string.getData("Map.img");
        if (mapImg == null) {
            log.info("[resource] enumerate map -> 0 ids (String.wz/Map.img missing)");
            return out;
        }
        // 递归：收集每个地区的直接数字子节点（地图 id）；跳过地区名（非数字）与属性 string 节点。
        for (Data region : mapImg.getChildren()) {
            if (region.getType() != DataType.PROPERTY) {
                continue;
            }
            for (Data candidate : region.getChildren()) {
                if (candidate.getType() != DataType.PROPERTY) {
                    continue; // 排除 <string streetName/mapName> 等属性节点
                }
                // 地图 id 节点下是 streetName/mapName 等 string 属性；再下一层没有 imgdir。
                // 若语言包多一层（地区→分区→id），candidate 本身非数字但其子节点才是 id。
                Integer id = parseId(candidate.getName());
                if (id != null) {
                    out.add(id);
                } else {
                    for (Data deeper : candidate.getChildren()) {
                        if (deeper.getType() != DataType.PROPERTY) {
                            continue;
                        }
                        Integer deepId = parseId(deeper.getName());
                        if (deepId != null) {
                            out.add(deepId);
                        }
                    }
                }
            }
        }
        log.info("[resource] enumerate map -> {} ids", out.size());
        return out;
    }

    /** 任务 id：Quest.wz/QuestInfo.img 下数字节点。 */
    private static Set<Integer> enumerateQuestIds() {
        Set<Integer> out = new LinkedHashSet<>();
        DataProvider quest = DataProviderFactory.getDataProvider(WZFiles.QUEST);
        Data info = quest.getData("QuestInfo.img");
        if (info != null) {
            for (Data child : info.getChildren()) {
                if (child.getType() != DataType.PROPERTY) {
                    continue; // 排除 <string name="0"> 等属性节点
                }
                Integer id = parseId(child.getName());
                if (id != null) {
                    out.add(id);
                }
            }
        }
        log.info("[resource] enumerate quest -> {} ids", out.size());
        return out;
    }

    /** 纯数字串才当 id（排除 "- 副本"、字母名、超长串）。 */
    private static Integer parseId(String raw) {
        if (raw == null || raw.isBlank() || !raw.chars().allMatch(Character::isDigit)) {
            return null;
        }
        try {
            int id = Integer.parseInt(raw);
            return id > 0 ? id : null;
        } catch (NumberFormatException e) {
            return null;
        }
    }
}
