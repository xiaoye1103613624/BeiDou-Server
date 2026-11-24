package org.gms.scripting.lowcode;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 低代码脚本模型（FlowGraph）。四类脚本（npc/quest/reactor/event）共用一套节点/连线结构，
 * 仅入口与注入变量不同。字段语义与导出器约定见 ScriptEmitter。
 *
 * <p>注意：本类为纯 POJO，由 Jackson 从 Web 提交的 JSON 反序列化；不依赖任何服务端运行时对象，
 * 便于独立 golden 测试。</p>
 */
public class FlowModel {
    /** 模型 schema 版本，当前 1。 */
    private int schemaVersion = 1;
    /** npc | quest | reactor | event */
    private String kind;
    /** npcId / questId / reactorId / eventName */
    private String targetKey;
    /** 可选脚本名（cm.getScriptName() / BeiDouSpecial 回退）。 */
    private String scriptName;
    /** npc | BeiDouSpecial | item */
    private String fallbackTarget;
    /** 起始节点 id；NPC 导出为 start()，Quest 导出为 startGraph 入口。 */
    private String entry;
    /** Quest 的交付入口节点 id；仅 quest 使用，导出为 end()。 */
    private String endEntry;
    /** Event 生命周期回调 → 子图起始节点 id，如 init -> "n_init"。 */
    private Map<String, String> lifecycleEntries = new LinkedHashMap<>();
    /** 脚本级 var 变量，值为 JS 字面量表达式。 */
    private Map<String, String> vars = new LinkedHashMap<>();
    private List<FlowNode> nodes = new ArrayList<>();

    public static class FlowNode {
        private String id;
        /** showText|showMenu|showYesNo|input|action|condition|end */
        private String type;
        private String label;
        /** 默认后继节点 id。 */
        private String next;
        // showText / showMenu / showYesNo / input 共用
        private String text;
        private String prompt;
        private String var;
        private Boolean numeric;
        private int speaker;
        /** sendNext|sendOk|sendNextPrev|sendYesNo|sendSimple|sendAcceptDecline|sendGetText|sendGetNumber */
        private String method;
        private Boolean nextLevel;
        private Boolean levelRouting;
        private String yesNext;
        private String noNext;
        private List<MenuOption> options = new ArrayList<>();
        // action / condition 共用
        private List<String> statements = new ArrayList<>();
        private String expression;
        private String trueNext;
        private String falseNext;
        // end
        private String endMethod;

        public String getId() { return id; }
        public void setId(String id) { this.id = id; }
        public String getType() { return type; }
        public void setType(String type) { this.type = type; }
        public String getLabel() { return label; }
        public void setLabel(String label) { this.label = label; }
        public String getNext() { return next; }
        public void setNext(String next) { this.next = next; }
        public String getText() { return text; }
        public void setText(String text) { this.text = text; }
        public String getPrompt() { return prompt; }
        public void setPrompt(String prompt) { this.prompt = prompt; }
        public String getVar() { return var; }
        public void setVar(String var) { this.var = var; }
        public Boolean getNumeric() { return numeric; }
        public void setNumeric(Boolean numeric) { this.numeric = numeric; }
        public int getSpeaker() { return speaker; }
        public void setSpeaker(int speaker) { this.speaker = speaker; }
        public String getMethod() { return method; }
        public void setMethod(String method) { this.method = method; }
        public Boolean getNextLevel() { return nextLevel; }
        public void setNextLevel(Boolean nextLevel) { this.nextLevel = nextLevel; }
        public Boolean getLevelRouting() { return levelRouting; }
        public void setLevelRouting(Boolean levelRouting) { this.levelRouting = levelRouting; }
        public String getYesNext() { return yesNext; }
        public void setYesNext(String yesNext) { this.yesNext = yesNext; }
        public String getNoNext() { return noNext; }
        public void setNoNext(String noNext) { this.noNext = noNext; }
        public List<MenuOption> getOptions() { return options; }
        public void setOptions(List<MenuOption> options) { this.options = options; }
        public List<String> getStatements() { return statements; }
        public void setStatements(List<String> statements) { this.statements = statements; }
        public String getExpression() { return expression; }
        public void setExpression(String expression) { this.expression = expression; }
        public String getTrueNext() { return trueNext; }
        public void setTrueNext(String trueNext) { this.trueNext = trueNext; }
        public String getFalseNext() { return falseNext; }
        public void setFalseNext(String falseNext) { this.falseNext = falseNext; }
        public String getEndMethod() { return endMethod; }
        public void setEndMethod(String endMethod) { this.endMethod = endMethod; }
    }

    public static class MenuOption {
        private String label;
        private String next;
        private int selection;

        public String getLabel() { return label; }
        public void setLabel(String label) { this.label = label; }
        public String getNext() { return next; }
        public void setNext(String next) { this.next = next; }
        public int getSelection() { return selection; }
        public void setSelection(int selection) { this.selection = selection; }
    }

    public int getSchemaVersion() { return schemaVersion; }
    public void setSchemaVersion(int schemaVersion) { this.schemaVersion = schemaVersion; }
    public String getKind() { return kind; }
    public void setKind(String kind) { this.kind = kind; }
    public String getTargetKey() { return targetKey; }
    public void setTargetKey(String targetKey) { this.targetKey = targetKey; }
    public String getScriptName() { return scriptName; }
    public void setScriptName(String scriptName) { this.scriptName = scriptName; }
    public String getFallbackTarget() { return fallbackTarget; }
    public void setFallbackTarget(String fallbackTarget) { this.fallbackTarget = fallbackTarget; }
    public String getEntry() { return entry; }
    public void setEntry(String entry) { this.entry = entry; }
    public String getEndEntry() { return endEntry; }
    public void setEndEntry(String endEntry) { this.endEntry = endEntry; }
    public Map<String, String> getLifecycleEntries() { return lifecycleEntries; }
    public void setLifecycleEntries(Map<String, String> lifecycleEntries) { this.lifecycleEntries = lifecycleEntries; }
    public Map<String, String> getVars() { return vars; }
    public void setVars(Map<String, String> vars) { this.vars = vars; }
    public List<FlowNode> getNodes() { return nodes; }
    public void setNodes(List<FlowNode> nodes) { this.nodes = nodes; }
}
