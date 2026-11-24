package org.gms.service;

import lombok.AllArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.gms.exception.BizException;
import org.gms.model.dto.FileTreeNodeDTO;
import org.gms.scripting.lowcode.FlowModel;
import org.springframework.stereotype.Service;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 已有 .js 脚本 → FlowModel 的「尽力而为」反向解析，供 Web 对话窗预览自带脚本。
 *
 * <p>诚实边界：真实脚本大量使用变量、数组、循环、嵌套条件（如 npc/1002000.js 的 townText[][]
 * + for 循环拼 #L 菜单），无法无损等价反向成有向图。本服务只做两件可靠的事：</p>
 * <ol>
 *   <li>推断 kind（start/action=npc、start/end=quest、act=reactor、init/setup=event）；</li>
 *   <li>按源码出现顺序提取 (cm|qm|im).sendXxx("字面量") 调用，生成 showText/showMenu/showYesNo 节点，
 *       并按顺序串联 next。动态拼接（传变量/表达式）的调用保留为一个占位 showText 节点。</li>
 * </ol>
 * 原文一律随 ParseResult.source 返回，UI 同时展示，避免用户误以为反向解析等价原脚本。
 */
@Slf4j
@Service
@AllArgsConstructor
public class ScriptParseService {
    private final FileTreeService fileTreeService;

    /** 反向解析结果。 */
    public static class ParseResult {
        public FlowModel flow;
        public String source;
        public String kind;
        public List<String> warnings = new ArrayList<>();
    }

    // (cm|qm|im).sendXxx( "literal" )  —— 只取字面量首参
    private static final Pattern SEND_CALL = Pattern.compile(
            "(?:cm|qm|im)\\.(sendNext|sendOk|sendSimple|sendYesNo|sendNextPrev|sendPrev|" +
            "sendAcceptDecline|sendGetText|sendGetNumber)\\s*\\(\\s*\"((?:\\\\.|[^\"\\\\])*)\"");
    // 动态调用：(cm|qm|im).sendXxx( 非引号开头
    private static final Pattern SEND_DYNAMIC = Pattern.compile(
            "(?:cm|qm|im)\\.(sendNext|sendOk|sendSimple|sendYesNo|sendNextPrev|sendPrev|" +
            "sendAcceptDecline|sendGetText|sendGetNumber)\\s*\\(\\s*(?!\")");
    private static final Pattern MENU_OPT = Pattern.compile("#L(\\d+)#([\\s\\S]*?)#l");

    public ParseResult parse(String currentKey, String title) {
        File file = fileTreeService.resolveByTreeKey(currentKey);
        if (!file.getName().equals(title)) throw new BizException("文件目录发生变动，请重新选择");
        String js;
        try {
            js = Files.readString(file.toPath(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new BizException("读取脚本失败: " + e.getMessage());
        }

        ParseResult r = new ParseResult();
        r.source = js;
        r.kind = inferKind(js);
        String targetKey = title.endsWith(".js") ? title.substring(0, title.length() - 3) : title;

        FlowModel f = new FlowModel();
        f.setSchemaVersion(1);
        f.setKind(r.kind);
        f.setTargetKey(targetKey);
        f.setEntry("n_0");

        List<FlowModel.FlowNode> nodes = new ArrayList<>();
        List<Hit> hits = extractHits(js);
        if (hits.isEmpty()) {
            FlowModel.FlowNode n = newNode("n_0", "showText");
            n.setText("[该脚本无字面量对话文本：可能全部使用变量/动态拼接，请查看“原始脚本”Tab]");
            n.setMethod("sendNext");
            nodes.add(n);
            r.warnings.add("未提取到字面量对话调用，仅显示占位");
        }
        for (int i = 0; i < hits.size(); i++) {
            Hit h = hits.get(i);
            String id = "n_" + i;
            String next = (i + 1 < hits.size()) ? "n_" + (i + 1) : null;
            FlowModel.FlowNode n = newNode(id, nodeType(h.method));
            n.setText(decode(h.text));
            n.setMethod(h.method);
            if ("showMenu".equals(n.getType())) {
                List<FlowModel.MenuOption> opts = new ArrayList<>();
                Matcher mm = MENU_OPT.matcher(n.getText());
                while (mm.find()) {
                    FlowModel.MenuOption o = new FlowModel.MenuOption();
                    o.setSelection(Integer.parseInt(mm.group(1)));
                    o.setLabel(stripMarks(mm.group(2)));
                    o.setNext(next != null ? next : id);
                    opts.add(o);
                }
                n.setOptions(opts);
                if (opts.isEmpty()) { n.setType("showText"); }
            } else if ("showYesNo".equals(n.getType())) {
                n.setLevelRouting(false);
                n.setYesNext(next);
                n.setNoNext(next);
            }
            n.setNext(next);
            nodes.add(n);
        }
        // 末尾补 end 节点，串联最后一个对话
        if (!nodes.isEmpty()) {
            FlowModel.FlowNode last = nodes.get(nodes.size() - 1);
            String endId = "n_end";
            FlowModel.FlowNode end = newNode(endId, "end");
            end.setEndMethod("dispose");
            nodes.add(end);
            if ("showYesNo".equals(last.getType())) {
                last.setYesNext(endId); last.setNoNext(endId);
            } else if (last.getOptions() != null && !last.getOptions().isEmpty()) {
                last.getOptions().forEach(o -> o.setNext(endId));
            } else {
                last.setNext(endId);
            }
        }
        f.setNodes(nodes);
        r.flow = f;

        long dynamic = SEND_DYNAMIC.matcher(js).results().count();
        if (dynamic > 0)
            r.warnings.add("检测到 " + dynamic + " 处动态对话（变量/拼接），其文本未纳入可视化，请查看原始脚本");
        r.warnings.add("反向解析仅提取字面量对话与窗口类型，不等价原脚本控制流（变量/循环/条件），不可直接回写覆盖");
        log.info("[LowCode] parsed {} kind={} nodes={} dyn={}", title, r.kind, nodes.size(), dynamic);
        return r;
    }

    private String inferKind(String js) {
        if (js.contains("function act(")) return "reactor";
        if (js.contains("function init(") && (js.contains("function setup(") || js.contains("playerEntry"))) return "event";
        boolean start = js.contains("function start(");
        boolean end = js.contains("function end(");
        boolean action = js.contains("function action(");
        if (start && end && !action) return "quest";
        if (start || action) return "npc";
        return "npc";
    }

    private List<Hit> extractHits(String js) {
        List<Hit> out = new ArrayList<>();
        Matcher m = SEND_CALL.matcher(js);
        while (m.find()) {
            // 去掉纯空白/纯标记的干扰前先保留（真实对话可能仅一个标记）
            out.add(new Hit(m.group(1), m.group(2)));
        }
        return out;
    }

    private static class Hit {
        final String method;
        final String text;
        Hit(String method, String text) { this.method = method; this.text = text; }
    }

    private String nodeType(String method) {
        return switch (method) {
            case "sendYesNo", "sendAcceptDecline" -> "showYesNo";
            case "sendSimple" -> "showMenu";
            case "sendGetText", "sendGetNumber" -> "input";
            default -> "showText";
        };
    }

    private FlowModel.FlowNode newNode(String id, String type) {
        FlowModel.FlowNode n = new FlowModel.FlowNode();
        n.setId(id); n.setType(type); return n;
    }

    /** 解码 JS 字符串转义：\r \n \" \\ 。 */
    private String decode(String s) {
        if (s == null) return "";
        return s.replace("\\r", "\r").replace("\\n", "\n")
                .replace("\\\"", "\"").replace("\\\\", "\\");
    }

    /** 去掉 #b/#r/#k/#m123# 等标记，得到菜单可读文本（供选项列表显示）。 */
    private String stripMarks(String s) {
        String r = s.replaceAll("#[bBrRkKeEnNdDgGcCiIvVsSfFhHxXyY]", "");
        r = r.replaceAll("#[tTpPmMqQoOzZ]\\d+#", "");
        return r.replace("\\r", "").replace("\\n", " ").trim();
    }
}
