package org.gms.scripting.lowcode;

import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;

/**
 * Golden 测试（无 JUnit 依赖，main 直跑；避免引入新测试框架）：
 * 1) NPC 模型导出含 start/level 函数、sendYesNoLevel(no,yes,text) 顺序正确；
 * 2) UTF-8 无 BOM；
 * 3) 四类 kind 均可导出且入口函数齐全；
 * 4) FlowValidator 拦截非法出边。
 * 运行：java -cp target/classes org.gms.scripting.lowcode.ScriptEmitterGoldenTest
 */
public class ScriptEmitterGoldenTest {
    public static void main(String[] args) throws Exception {
        FlowModel npc = npcModel();
        String js = ScriptEmitter.emit(npc);
        byte[] bytes = js.getBytes(StandardCharsets.UTF_8);
        check("UTF-8 无 BOM", !(bytes[0] == (byte)0xEF && bytes[1] == (byte)0xBB && bytes[2] == (byte)0xBF));
        check("含 start 入口", js.contains("function start()"));
        check("含 level 函数", js.contains("function leveln_welcome("));
        check("BEGIN/END 标记", js.contains(ScriptEmitter.BEGIN_MARKER) && js.contains(ScriptEmitter.END_MARKER));
        check("sendYesNoLevel(no,yes) 顺序", js.contains("cm.sendYesNoLevel(\"leveln_end\", \"leveln_choose\","));
        check("showMenu 文本", ScriptEmitter.emit(menuNpc()).contains("function leveln_menu("));
        check("#b#k 标记原样保留", js.contains("#b明珠港#k"));
        check("sendNextSelectLevel 菜单路由", ScriptEmitter.emit(menuNpc()).contains("cm.sendNextSelectLevel(\"leveln_menu_sel\""));

        check("Quest 导出 start/end", both(ScriptEmitter.emit(questModel()), "function start(", "function end("));
        check("Reactor 导出 act()", ScriptEmitter.emit(reactorModel()).contains("function act()"));
        check("Event 导出 init/setup", both(ScriptEmitter.emit(eventModel()), "function init(", "function setup("));

        // 校验器拦截非法出边
        FlowModel bad = npcModel();
        bad.getNodes().get(0).setNext("n_not_exist");
        boolean rejected = false;
        try { ScriptEmitter.emit(bad); } catch (Exception e) { rejected = true; }
        check("非法出边被拒绝", rejected);

        System.out.println("ALL GOLDEN CHECKS PASSED");
    }

    private static boolean both(String s, String a, String b) { return s.contains(a) && s.contains(b); }
    private static void check(String name, boolean ok) {
        System.out.println((ok ? "PASS " : "FAIL ") + name);
        if (!ok) throw new AssertionError(name);
    }

    private static FlowModel.FlowNode node(String id, String type) {
        FlowModel.FlowNode n = new FlowModel.FlowNode(); n.setId(id); n.setType(type); return n;
    }
    private static FlowModel npcModel() {
        FlowModel f = new FlowModel(); f.setKind("npc"); f.setTargetKey("9000000"); f.setEntry("n_welcome");
        FlowModel.FlowNode a = node("n_welcome", "showText");
        a.setText("欢迎来到#b明珠港#k，要传送吗？"); a.setMethod("sendNext"); a.setNext("n_confirm");
        FlowModel.FlowNode y = node("n_confirm", "showYesNo");
        y.setText("确认传送?"); y.setLevelRouting(true); y.setYesNext("n_choose"); y.setNoNext("n_end");
        FlowModel.FlowNode b = node("n_choose", "showText"); b.setText("选择"); b.setMethod("sendOk"); b.setNext("n_end");
        FlowModel.FlowNode c = node("n_end", "end"); c.setEndMethod("dispose");
        f.setNodes(new ArrayList<>(List.of(a, y, b, c))); return f;
    }
    private static FlowModel menuNpc() {
        FlowModel f = new FlowModel(); f.setKind("npc"); f.setTargetKey("9000001"); f.setEntry("n_menu");
        FlowModel.FlowNode a = node("n_menu", "showMenu"); a.setText("#b目的地#k");
        FlowModel.MenuOption o = new FlowModel.MenuOption(); o.setSelection(0); o.setLabel("勇士部落"); o.setNext("n_end");
        a.setOptions(new ArrayList<>(List.of(o)));
        FlowModel.FlowNode c = node("n_end", "end"); c.setEndMethod("dispose");
        f.setNodes(new ArrayList<>(List.of(a, c))); return f;
    }
    private static FlowModel questModel() {
        FlowModel f = new FlowModel(); f.setKind("quest"); f.setTargetKey("20001"); f.setEntry("q_start"); f.setEndEntry("q_end");
        FlowModel.FlowNode a = node("q_start", "showText"); a.setText("接任务?"); a.setMethod("sendNext"); a.setNext("q_end");
        FlowModel.FlowNode b = node("q_end", "end"); b.setEndMethod("dispose");
        f.setNodes(new ArrayList<>(List.of(a, b))); return f;
    }
    private static FlowModel reactorModel() {
        FlowModel f = new FlowModel(); f.setKind("reactor"); f.setTargetKey("9208001"); f.setEntry("r_act");
        FlowModel.FlowNode a = node("r_act", "action"); a.setStatements(new ArrayList<>(List.of("rm.mapMessage(5, \"触发\");")));
        f.setNodes(new ArrayList<>(List.of(a))); return f;
    }
    private static FlowModel eventModel() {
        FlowModel f = new FlowModel(); f.setKind("event"); f.setTargetKey("q3239");
        f.setLifecycleEntries(new LinkedHashMap<>(Map.of("init", "e_init", "setup", "e_setup")));
        FlowModel.FlowNode a = node("e_init", "action"); a.setStatements(new ArrayList<>(List.of("em.setProperty(\"noEntry\",\"false\");")));
        FlowModel.FlowNode b = node("e_setup", "action"); b.setStatements(new ArrayList<>(List.of("var eim = em.newInstance(\"q3239\");")));
        f.setNodes(new ArrayList<>(List.of(a, b))); return f;
    }
}
