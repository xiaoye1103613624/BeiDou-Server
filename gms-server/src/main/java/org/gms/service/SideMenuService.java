package org.gms.service;

import lombok.AllArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.gms.dao.entity.SideMenuDO;
import org.gms.dao.mapper.SideMenuMapper;
import org.gms.util.RuntimePaths;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 侧栏功能菜单服务 — DB 权威 JSON 快照 + revision 版本下发。
 * Web 保存整棵菜单树 → json_text 写回 + revision++；客户端按 revision 热重载。
 */
@Service
@AllArgsConstructor
@Slf4j
public class SideMenuService {
    private final SideMenuMapper mapper;

    /** 当前快照（表空返回 null，调用方回退 builtin_seed）。 */
    public SideMenuDO current() {
        List<SideMenuDO> rows = mapper.selectAll();
        return rows == null || rows.isEmpty() ? null : rows.get(0);
    }

    /** 当前 revision（空表=0）。 */
    public long revision() {
        SideMenuDO cur = current();
        return cur == null || cur.getRevision() == null ? 0L : cur.getRevision();
    }

    /** 下发用：{schemaVersion, revision, jsonText}。表空时回退内置分类种子。 */
    public Map<String, Object> snapshot() {
        Map<String, Object> out = new LinkedHashMap<>();
        SideMenuDO cur = current();
        String json = cur == null ? null : cur.getJsonText();
        // 迁移初始快照是空 items 占位；Web 未保存前回退到内置分类树。
        if (json == null || json.length() < 200 || !json.contains("folder_daily"))
            json = defaultSeedJson();
        out.put("revision", cur == null ? 1L : cur.getRevision());
        out.put("jsonText", json);
        return out;
    }

    /**
     * 内置分类种子（与客户端 SideMenuConfig::builtin_seed 对齐）：root 叶子 + 4 目录，
     * folder/leaf 均带 order；Web 首次加载即可见并在此基础上编辑。
     */
    public String defaultSeedJson() {
        StringBuilder j = new StringBuilder();
        j.append("{\"schemaVersion\":1,\"revision\":3,\"features\":[],\"icons\":[],\"items\":[");
        // 有原生快捷键的入口不挂侧栏：任务(J)/活动(V)/勋章/世界地图/怪物手册等。
        j.append(item("folder_daily", null, "folder", "日常", "Daily", 10, "Builtin", ""));
        j.append(',').append(item("folder_combat", null, "folder", "战斗", "GalaxyStar", 20, "Builtin", ""));
        j.append(',').append(item("folder_event", null, "folder", "活动", "dailyGift", 30, "Builtin", ""));
        j.append(',').append(item("folder_tools", null, "folder", "工具", "Content", 40, "Builtin", ""));
        // 日常
        j.append(',').append(item("leaf_checkin", "folder_daily", "leaf", "每日签到", "attendance", 10, "Builtin", "dailycheckin"));
        j.append(',').append(item("leaf_dailygift", "folder_daily", "leaf", "每日礼物", "dailyGift", 20, "Builtin", "dailygift"));
        // 战斗
        j.append(',').append(item("leaf_dpt", "folder_combat", "leaf", "伤害统计", "GalaxyStar", 10, "Builtin", "damagerank"));
        j.append(',').append(item("leaf_witch", "folder_combat", "leaf", "魔女森林", "Absolute", 20, "Builtin", "witchforest"));
        j.append(',').append(item("leaf_breakthrough", "folder_combat", "leaf", "突破石", "collection", 30, "Builtin", "breakthroughstone"));
        j.append(',').append(item("leaf_enhance", "folder_combat", "leaf", "强化", "Content", 40, "Builtin", "enhance"));
        j.append(',').append(item("leaf_damageskin", "folder_combat", "leaf", "伤害皮肤", "19thEvent", 50, "Builtin", "damageskin"));
        // 活动
        j.append(',').append(item("leaf_cashwin", "folder_event", "leaf", "现金商店窗", "19thEvent", 10, "Builtin", "windowcashshop"));
        j.append(',').append(item("leaf_emoticon", "folder_event", "leaf", "聊天表情", "13thBalloon", 20, "Builtin", "chatemoticon"));
        j.append(',').append(item("leaf_mystic", "folder_event", "leaf", "神秘徽章", "mapleHelper", 30, "Builtin", "mysticbadge"));
        // 工具（侧栏专属 / 扩展）
        j.append(',').append(item("leaf_dye", "folder_tools", "leaf", "装备染色", "mapleStyle", 10, "Builtin", "colorprism"));
        j.append(',').append(item("leaf_beauty", "folder_tools", "leaf", "美容院", "mapleStyle", 90, "Builtin", "beautysalon"));
        j.append(',').append(item("leaf_anvil", "folder_tools", "leaf", "融合外观", "Anvil", 100, "Builtin", "fusionanvil"));
        j.append("]}");
        return j.toString();
    }

    private String item(String id, String parent, String kind, String title,
                        String icon, int order, String action, String arg) {
        return String.format(
                "{\"id\":\"%s\",\"parentId\":%s,\"kind\":\"%s\",\"enabled\":true,\"title\":\"%s\","
                        + "\"iconKey\":\"%s\",\"order\":%d,\"action\":\"%s\",\"arg\":\"%s\"}",
                id, parent == null ? "null" : "\"" + parent + "\"", kind, title, icon, order, action, arg);
    }

    /** Web 保存整棵菜单树：写 json_text，revision++，返回新 revision。 */
    @Transactional(rollbackFor = Exception.class)
    public long save(String jsonText, String remark) {
        if (jsonText == null || jsonText.isEmpty())
            throw new IllegalArgumentException("jsonText required");
        SideMenuDO cur = current();
        long next = (cur == null || cur.getRevision() == null ? 0L : cur.getRevision()) + 1;
        if (cur == null) {
            SideMenuDO row = SideMenuDO.builder()
                    .revision(next).jsonText(jsonText).remark(remark == null ? "" : remark)
                    .createTime(new Date()).updateTime(new Date()).build();
            mapper.insert(row);
        } else {
            cur.setRevision(next);
            cur.setJsonText(jsonText);
            cur.setRemark(remark == null ? (cur.getRemark() == null ? "" : cur.getRemark()) : remark);
            cur.setUpdateTime(new Date());
            mapper.update(cur);
        }
        log.info("[side-menu] saved revision={} bytes={}", next, jsonText.length());
        broadcast((int) next, jsonText);
        return next;
    }

    /**
     * 全服广播最新菜单树（0x3743）。Web 保存后即时下发，在线客户端热重载。
     * 与 SkillSchemeManager.broadcast() 同范式；无在线玩家时 broadcastPacket 自然空转。
     */
    public void broadcast(int revision, String jsonText) {
        org.gms.net.packet.Packet packet =
                org.gms.util.PacketCreator.sideMenuSync(revision, jsonText);
        for (org.gms.net.server.world.World world
                : org.gms.net.server.Server.getInstance().getWorlds()) {
            world.broadcastPacket(packet);
        }
    }

    /** 对单个玩家下发（登录时调用）。 */
    public void sendTo(org.gms.client.Client client) {
        if (client == null || client.getPlayer() == null) return;
        SideMenuDO cur = current();
        int rev = cur == null || cur.getRevision() == null ? 1 : cur.getRevision().intValue();
        String json = cur == null ? null : cur.getJsonText();
        if (json == null || json.length() < 200 || !json.contains("folder_daily"))
            json = defaultSeedJson();
        client.sendPacket(org.gms.util.PacketCreator.sideMenuSync(rev, json));
    }

    /**
     * 绑定下拉：可挂载内置功能（排除自带快捷键的原生入口，避免与 KeyConfig 重复）。
     * 有键不挂：questlog/event/medal/worldmap/monsterbook/option/sys/game/equip 等。
     */
    public List<Map<String, Object>> bindableFeatures() {
        String[][] ids = {
                {"dailygift", "每日礼物"},
                {"damagerank", "伤害统计"}, {"dailycheckin", "每日签到"},
                {"colorprism", "装备染色"}, {"witchforest", "魔女森林"},
                {"breakthroughstone", "突破石"}, {"enhance", "强化"},
                {"chatemoticon", "聊天表情"}, {"mysticbadge", "神秘徽章"},
                {"windowcashshop", "现金商店窗"},
                {"damageskin", "伤害皮肤"}, {"beautysalon", "美容院"}, {"fusionanvil", "融合外观"}
        };
        List<Map<String, Object>> out = new ArrayList<>();
        for (String[] e : ids) {
            Map<String, Object> f = new LinkedHashMap<>();
            f.put("id", e[0]);
            f.put("title", e[1]);
            f.put("enabled", true);
            out.add(f);
        }
        return out;
    }

    /** 可选图标 key（与 ICON 1..21 + Anvil 对齐）。 */
    public List<String> iconKeys() {
        List<String> keys = new ArrayList<>();
        String[] arr = {
                "GalaxyStar", "EventList", "Event", "Daily", "dailyGift", "Content",
                "collection", "attendance", "advRemaster", "Achieve", "Absolute",
                "19thEvent", "17thEvent", "13thBalloon", "itemCollection", "mapleHelper",
                "mapleStyle", "mapleAlarm", "PL_2018CNY", "wz2_UEvent", "Xmas", "Anvil"
        };
        for (String k : arr) keys.add(k);
        return keys;
    }

    /**
     * 可绑定 NPC 脚本列表：扫描 scripts/npc 下数字文件名（如 1002000.js → id=1002000）。
     * Web NpcScript 绑定时用；客户端 arg 填 npcId 或 npcId:shop。
     */
    public List<Map<String, Object>> listNpcScripts() {
        List<Map<String, Object>> out = new ArrayList<>();
        try {
            Path npcDir = RuntimePaths.getScriptsHome().resolve("npc");
            if (!Files.isDirectory(npcDir)) {
                log.warn("[side-menu] scripts/npc missing: {}", npcDir);
                return out;
            }
            try (var stream = Files.list(npcDir)) {
                stream.filter(Files::isRegularFile)
                        .map(p -> p.getFileName().toString())
                        .filter(n -> n.endsWith(".js") || n.endsWith(".ts"))
                        .sorted()
                        .forEach(name -> {
                            String stem = name.substring(0, name.lastIndexOf('.'));
                            // 仅数字 npcId；命名脚本仍可手填
                            if (!stem.matches("\\d+")) return;
                            Map<String, Object> row = new LinkedHashMap<>();
                            row.put("id", stem);
                            row.put("file", name);
                            row.put("label", stem + " (" + name + ")");
                            out.add(row);
                        });
            }
        } catch (Exception e) {
            log.warn("[side-menu] listNpcScripts failed: {}", e.toString());
        }
        return out;
    }
}
