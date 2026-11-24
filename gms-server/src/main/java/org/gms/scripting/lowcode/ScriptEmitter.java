package org.gms.scripting.lowcode;

import org.gms.exception.BizException;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;

/**
 * 把 FlowModel 导出为 BeiDou GraalJS 引擎可直接 eval 的 .js 源码。
 *
 * <p>签名严格取自实读源码，禁止臆造：</p>
 * <ul>
 *   <li>NPCConversationManager.java:1209 sendNextLevel(next, text)</li>
 *   <li>:1222 sendLastLevel(last, text)</li>
 *   <li>:1236 sendLastNextLevel(last, next, text)</li>
 *   <li>:1250 sendOkLevel(next, text)</li>
 *   <li>:1273 sendSelectLevel(prefix, text) → 路由 level+prefix+selection</li>
 *   <li>:1286 sendNextSelectLevel(next, text) → 路由 level+next(selection)</li>
 *   <li>:1302 getInputNumberLevel(next, text, def, min, max)</li>
 *   <li>:1315 getInputTextLevel(next, text)</li>
 *   <li>:1329 sendAcceptDeclineLevel(decline, accept, text)</li>
 *   <li>:1344 sendYesNoLevel(no, yes, text)</li>
 *   <li>NPCScriptManager.java:203/210/217/226/228 → 实际调用 level&lt;name&gt; 函数</li>
 * </ul>
 */
public final class ScriptEmitter {
    public static final String BEGIN_MARKER = "// >>> LOWCODE:BEGIN";
    public static final String END_MARKER = "// <<< LOWCODE:END";
    private static final String GEN_VERSION = "1.0";
    private static final DateTimeFormatter TS = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private ScriptEmitter() {}

    public static String emit(FlowModel flow) {
        FlowValidator.validate(flow);
        StringBuilder sb = new StringBuilder();
        sb.append("/*\n * LOWCODE GENERATED - do not edit inside BEGIN/END markers.\n")
          .append(" * kind=").append(flow.getKind())
          .append(" targetKey=").append(flow.getTargetKey())
          .append(" generated=").append(LocalDateTime.now().format(TS))
          .append(" generator=").append(GEN_VERSION)
          .append(" modelHash=").append(hash(flow))
          .append("\n */\n");
        sb.append(BEGIN_MARKER).append(" v1 hash=").append(hash(flow)).append('\n');

        if (flow.getVars() != null) {
            for (Map.Entry<String, String> e : flow.getVars().entrySet())
                sb.append("var ").append(e.getKey()).append(" = ").append(nullToEmpty(e.getValue())).append(";\n");
        }

        switch (flow.getKind()) {
            case "npc" -> emitNpc(flow, sb);
            case "quest" -> emitQuest(flow, sb);
            case "reactor" -> emitReactor(flow, sb);
            case "event" -> emitEvent(flow, sb);
            default -> throw new BizException("未知脚本类型: " + flow.getKind());
        }
        sb.append(END_MARKER).append('\n');
        return sb.toString();
    }

    // ---------------- NPC：nextLevel 函数路由 ----------------
    private static void emitNpc(FlowModel f, StringBuilder sb) {
        Map<String, FlowModel.FlowNode> nodes = index(f);
        // 收集 input 的 var，声明为脚本级变量（getInputXxxLevel 把值作为参数传给 level 函数）
        for (FlowModel.FlowNode n : f.getNodes())
            if ("input".equals(n.getType()) && n.getVar() != null)
                sb.append("var ").append(n.getVar()).append(";\n");

        sb.append("function start() { level").append(f.getEntry()).append("(); }\n");
        for (FlowModel.FlowNode n : f.getNodes()) {
            sb.append("function level").append(n.getId()).append("(inputValue) {\n");
            if ("input".equals(n.getType()) && n.getVar() != null)
                sb.append("  if (typeof inputValue !== 'undefined') ").append(n.getVar()).append(" = inputValue;\n");
            emitNpcNode(n, nodes, sb);
            sb.append("}\n");
            // showMenu 的分派函数：sendNextSelectLevel 会调用 level<nodeId>_sel(selection)
            if ("showMenu".equals(n.getType())) {
                sb.append("function level").append(n.getId()).append("_sel(selection) {\n  switch (selection) {\n");
                for (FlowModel.MenuOption o : n.getOptions())
                    sb.append("    case ").append(o.getSelection()).append(": level").append(o.getNext()).append("(); break;\n");
                sb.append("    default: cm.dispose();\n  }\n}\n");
            }
        }
    }

    private static void emitNpcNode(FlowModel.FlowNode n, Map<String, FlowModel.FlowNode> nodes, StringBuilder sb) {
        switch (n.getType()) {
            case "showText" -> {
                String text = q(n.getText());
                String method = n.getMethod() == null ? "sendNext" : n.getMethod();
                boolean route = Boolean.TRUE.equals(n.getNextLevel()) && has(n.getNext());
                switch (method) {
                    case "sendNext" -> {
                        if (route) sb.append("  cm.sendNextLevel(\"level").append(n.getNext()).append("\", ").append(text).append(");\n");
                        else { sb.append("  cm.sendNext(").append(text).append(");\n"); tail(n, sb); }
                    }
                    case "sendOk" -> {
                        if (route) sb.append("  cm.sendOkLevel(\"level").append(n.getNext()).append("\", ").append(text).append(");\n");
                        else sb.append("  cm.sendOk(").append(text).append(");\n  cm.dispose();\n");
                    }
                    case "sendNextPrev" -> {
                        String prev = has(n.getNext()) ? n.getNext() : n.getId();
                        if (route) sb.append("  cm.sendLastNextLevel(\"level").append(prev).append("\", \"level")
                                  .append(n.getNext()).append("\", ").append(text).append(");\n");
                        else { sb.append("  cm.sendNextPrev(").append(text).append(");\n"); tail(n, sb); }
                    }
                    case "sendSimple" -> {
                        sb.append("  cm.sendNextSelectLevel(\"level").append(n.getId()).append("_sel\", ").append(text).append(");\n");
                    }
                    default -> throw new BizException("showText 不支持的 method: " + method);
                }
            }
            case "showMenu" -> {
                // 菜单文本由模型文本 + #L<sel>#label#l 列表组成
                StringBuilder menu = new StringBuilder(n.getText() == null ? "" : n.getText());
                for (FlowModel.MenuOption o : n.getOptions())
                    menu.append("\\r\\n#L").append(o.getSelection()).append("#").append(nullToEmpty(o.getLabel())).append("#l");
                sb.append("  cm.sendNextSelectLevel(\"level").append(n.getId()).append("_sel\", ").append(q(menu.toString())).append(");\n");
            }
            case "showYesNo" -> {
                if (Boolean.TRUE.equals(n.getLevelRouting())) {
                    sb.append("  cm.sendYesNoLevel(\"level").append(n.getNoNext()).append("\", \"level")
                      .append(n.getYesNext()).append("\", ").append(q(n.getText())).append(");\n");
                } else {
                    // 传统 action 模式：生成 action(mode,type,selection) 不支持，强制走路由
                    sb.append("  cm.sendYesNoLevel(\"level").append(n.getNoNext()).append("\", \"level")
                      .append(n.getYesNext()).append("\", ").append(q(n.getText())).append(");\n");
                }
            }
            case "input" -> {
                String prompt = q(n.getPrompt() != null ? n.getPrompt() : n.getText());
                if (Boolean.TRUE.equals(n.getNumeric())) {
                    sb.append("  cm.getInputNumberLevel(\"level").append(n.getNext()).append("\", ")
                      .append(prompt).append(", 0, 0, 999999);\n");
                } else {
                    sb.append("  cm.getInputTextLevel(\"level").append(n.getNext()).append("\", ").append(prompt).append(");\n");
                }
            }
            case "action" -> {
                if (n.getStatements() != null)
                    for (String stmt : n.getStatements()) sb.append("  ").append(stmt.trim()).append('\n');
                tail(n, sb);
            }
            case "condition" -> {
                sb.append("  if (").append(n.getExpression()).append(") { level").append(n.getTrueNext())
                  .append("(); } else { level").append(n.getFalseNext()).append("(); }\n");
            }
            case "end" -> {
                if ("ok".equals(n.getEndMethod())) sb.append("  cm.sendOk(").append(q(n.getText())).append(");\n");
                sb.append("  cm.dispose();\n");
            }
            default -> throw new BizException("未处理节点: " + n.getType());
        }
    }

    private static void tail(FlowModel.FlowNode n, StringBuilder sb) {
        if (has(n.getNext())) sb.append("  level").append(n.getNext()).append("();\n");
    }

    // ---------------- Quest：status 状态机（qm 无 nextLevel 路由） ----------------
    private static void emitQuest(FlowModel f, StringBuilder sb) {
        Map<String, FlowModel.FlowNode> nodes = index(f);
        sb.append("var status = -1;\n");
        emitQuestGraph(f, sb, nodes, "start", f.getEntry(), "qm");
        emitQuestGraph(f, sb, nodes, "end", f.getEndEntry(), "qm");
    }

    private static void emitQuestGraph(FlowModel f, StringBuilder sb, Map<String, FlowModel.FlowNode> nodes,
                                       String fn, String entry, String api) {
        sb.append("function ").append(fn).append("(mode, type, selection) {\n")
          .append("  if (mode == -1) { ").append(api).append(".dispose(); return; }\n")
          .append("  if (mode == 0 && type > 0) { ").append(api).append(".dispose(); return; }\n")
          .append("  if (mode == 1) status++; else status--;\n")
          .append("  switch (status) {\n");
        // 线性链 + 分支：为每个可达节点分配 case
        Map<String, Integer> caseOf = new HashMap<>();
        assignCases(nodes, entry, caseOf, new HashSet<>());
        for (Map.Entry<String, Integer> e : caseOf.entrySet()) {
            FlowModel.FlowNode n = nodes.get(e.getKey());
            sb.append("    case ").append(e.getValue()).append(":\n");
            emitQuestNode(n, nodes, caseOf, api, sb);
            sb.append("      break;\n");
        }
        sb.append("    default: ").append(api).append(".dispose();\n  }\n}\n");
    }

    private static void assignCases(Map<String, FlowModel.FlowNode> nodes, String id,
                                    Map<String, Integer> out, Set<String> seen) {
        if (id == null || !seen.add(id)) return;
        out.put(id, out.size());
        FlowModel.FlowNode n = nodes.get(id);
        if (n == null) return;
        switch (n.getType()) {
            case "showText", "action", "input" -> assignCases(nodes, n.getNext(), out, seen);
            case "showMenu" -> { for (FlowModel.MenuOption o : n.getOptions()) assignCases(nodes, o.getNext(), out, seen); }
            case "showYesNo" -> { assignCases(nodes, n.getYesNext(), out, seen); assignCases(nodes, n.getNoNext(), out, seen); }
            case "condition" -> { assignCases(nodes, n.getTrueNext(), out, seen); assignCases(nodes, n.getFalseNext(), out, seen); }
            default -> { }
        }
    }

    private static void emitQuestNode(FlowModel.FlowNode n, Map<String, FlowModel.FlowNode> nodes,
                                      Map<String, Integer> caseOf, String api, StringBuilder sb) {
        switch (n.getType()) {
            case "showText" -> sb.append("      ").append(api).append(".").append(def(n.getMethod(), "sendNext"))
                                  .append("(").append(q(n.getText())).append(");\n");
            case "showMenu" -> {
                StringBuilder m = new StringBuilder(n.getText() == null ? "" : n.getText());
                for (FlowModel.MenuOption o : n.getOptions())
                    m.append("\\r\\n#L").append(o.getSelection()).append("#").append(nullToEmpty(o.getLabel())).append("#l");
                sb.append("      ").append(api).append(".sendSimple(").append(q(m.toString())).append(");\n");
                sb.append("      if (selection >= 0) { switch (selection) {\n");
                for (FlowModel.MenuOption o : n.getOptions())
                    sb.append("        case ").append(o.getSelection()).append(": status = ")
                      .append(caseOf.getOrDefault(o.getNext(), 0)).append(" - 1; ").append(api).append("(1,0,0); break;\n");
                sb.append("      } }\n");
            }
            case "showYesNo" -> {
                sb.append("      ").append(api).append(".sendYesNo(").append(q(n.getText())).append(");\n")
                  .append("      status = ").append(caseOf.getOrDefault(n.getYesNext(), 0)).append(" - 1;\n")
                  .append("      if (mode == 0) status = ").append(caseOf.getOrDefault(n.getNoNext(), 0)).append(" - 1;\n");
            }
            case "input" -> {
                sb.append("      ").append(api).append(".").append(Boolean.TRUE.equals(n.getNumeric()) ? "sendGetNumber" : "sendGetText")
                  .append("(").append(q(n.getPrompt() != null ? n.getPrompt() : n.getText())).append(");\n")
                  .append("      var ").append(n.getVar()).append(" = ").append(api).append(".getText();\n");
            }
            case "action" -> { for (String s : n.getStatements()) sb.append("      ").append(s.trim()).append('\n'); }
            case "condition" -> sb.append("      status = (").append(n.getExpression()).append(") ? ")
                                  .append(caseOf.getOrDefault(n.getTrueNext(), 0)).append(" - 1 : ")
                                  .append(caseOf.getOrDefault(n.getFalseNext(), 0)).append(" - 1; ")
                                  .append(api).append("(1,0,0);\n");
            case "end" -> sb.append("      ").append(api).append(".dispose();\n");
            default -> { }
        }
    }

    // ---------------- Reactor：act() 直线 + 条件 ----------------
    private static void emitReactor(FlowModel f, StringBuilder sb) {
        sb.append("function act() {\n");
        Map<String, FlowModel.FlowNode> nodes = index(f);
        emitStraight(sb, nodes, f.getEntry(), "rm", new HashSet<>());
        sb.append("}\n");
    }

    // ---------------- Event：每个生命周期回调一张子图 ----------------
    private static void emitEvent(FlowModel f, StringBuilder sb) {
        Map<String, FlowModel.FlowNode> nodes = index(f);
        for (Map.Entry<String, String> e : f.getLifecycleEntries().entrySet()) {
            String args = switch (e.getKey()) {
                case "setup" -> "eim, leaderid";
                case "playerEntry", "playerExit", "playerLeft", "changedMap", "changedLeader",
                     "monsterKilled", "playerDead", "monsterRevive", "playerRevive" -> "eim, player";
                case "scheduledTimeout", "timeOut", "end", "disbandParty", "clearPQ",
                     "afterSetup", "allMonstersDead" -> "eim";
                default -> "";
            };
            sb.append("function ").append(e.getKey()).append("(").append(args).append(") {\n");
            emitStraight(sb, nodes, e.getValue(), "em", new HashSet<>());
            sb.append("}\n");
        }
    }

    private static void emitStraight(StringBuilder sb, Map<String, FlowModel.FlowNode> nodes,
                                     String id, String api, Set<String> seen) {
        if (id == null || !seen.add(id)) return;
        FlowModel.FlowNode n = nodes.get(id);
        if (n == null) return;
        switch (n.getType()) {
            case "action" -> { for (String s : n.getStatements()) sb.append("  ").append(s.trim()).append('\n'); }
            case "condition" -> {
                sb.append("  if (").append(n.getExpression()).append(") {\n");
                emitStraight(sb, nodes, n.getTrueNext(), api, new HashSet<>(seen));
                sb.append("  } else {\n");
                emitStraight(sb, nodes, n.getFalseNext(), api, new HashSet<>(seen));
                sb.append("  }\n");
                return;
            }
            case "showText" -> sb.append("  ").append(api).append(".").append(def(n.getMethod(), "sendNext"))
                                  .append("(").append(q(n.getText())).append(");\n");
            case "end" -> { return; }
            default -> { }
        }
        emitStraight(sb, nodes, n.getNext(), api, seen);
    }

    // 工具方法
    private static Map<String, FlowModel.FlowNode> index(FlowModel f) {
        Map<String, FlowModel.FlowNode> m = new LinkedHashMap<>();
        for (FlowModel.FlowNode n : f.getNodes()) m.put(n.getId(), n);
        return m;
    }
    private static boolean has(String s) { return s != null && !s.isBlank(); }
    private static String def(String s, String d) { return has(s) ? s : d; }
    private static String nullToEmpty(String s) { return s == null ? "" : s; }
    /** JS 字符串字面量转义：反斜杠、双引号、CR/LF。中文原样保留（引擎按 UTF-8 读，AbstractScriptManager.java:81）。 */
    private static String q(String s) {
        if (s == null) return "\"\"";
        return "\"" + s.replace("\\", "\\\\").replace("\"", "\\\"")
                .replace("\r", "\\r").replace("\n", "\\n") + "\"";
    }
    private static String hash(FlowModel f) {
        try {
            String raw = com.alibaba.fastjson2.JSON.toJSONString(f);
            byte[] md = MessageDigest.getInstance("SHA-256").digest(raw.getBytes(StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder();
            for (int i = 0; i < 8; i++) sb.append(String.format("%02x", md[i]));
            return sb.toString();
        } catch (Exception e) {
            return Integer.toHexString(System.identityHashCode(f));
        }
    }
}
