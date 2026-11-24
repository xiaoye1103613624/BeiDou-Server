package org.gms.scripting.lowcode;

import org.gms.exception.BizException;

import java.util.*;
import java.util.regex.Pattern;

/** FlowModel 的 schema + 语义校验。所有错误统一抛 BizException，由 Controller 的全局异常处理转成 ResultBody。 */
public final class FlowValidator {
    private static final Pattern JAVA_IDENT = Pattern.compile("^[A-Za-z_$][A-Za-z0-9_$]*$");
    private static final Set<String> KINDS = Set.of("npc", "quest", "reactor", "event");
    private static final Set<String> NODE_TYPES = Set.of(
            "showText", "showMenu", "showYesNo", "input", "action", "condition", "end");
    private static final Set<String> LIFECYCLES = Set.of(
            "init", "setup", "afterSetup", "playerEntry", "playerExit", "playerLeft",
            "changedMap", "changedLeader", "scheduledTimeout", "timeOut", "disbandParty",
            "clearPQ", "monsterKilled", "allMonstersDead", "playerDead", "monsterRevive",
            "playerRevive", "dispose");

    private FlowValidator() {}

    public static void validate(FlowModel flow) {
        if (flow == null) throw new BizException("低代码模型为空");
        if (flow.getSchemaVersion() != 1) throw new BizException("不支持的 schemaVersion: " + flow.getSchemaVersion());
        if (flow.getKind() == null || !KINDS.contains(flow.getKind()))
            throw new BizException("kind 非法: " + flow.getKind());
        if (flow.getTargetKey() == null || flow.getTargetKey().isBlank())
            throw new BizException("targetKey 不能为空");
        if (flow.getNodes() == null || flow.getNodes().isEmpty())
            throw new BizException("nodes 不能为空");

        Map<String, FlowModel.FlowNode> byId = new LinkedHashMap<>();
        for (FlowModel.FlowNode node : flow.getNodes()) {
            if (node == null || node.getId() == null || node.getId().isBlank())
                throw new BizException("存在无 id 的节点");
            if (!JAVA_IDENT.matcher(node.getId()).matches())
                throw new BizException("节点 id 非法（须为 JS 标识符）: " + node.getId());
            if (byId.put(node.getId(), node) != null)
                throw new BizException("节点 id 重复: " + node.getId());
            if (node.getType() == null || !NODE_TYPES.contains(node.getType()))
                throw new BizException("节点 " + node.getId() + " type 非法: " + node.getType());
        }

        // 入口存在性（按 kind 区分）
        if ("npc".equals(flow.getKind()) || "quest".equals(flow.getKind())) {
            requireNode(byId, flow.getEntry(), "entry");
        }
        if ("quest".equals(flow.getKind())) requireNode(byId, flow.getEndEntry(), "endEntry");
        if ("event".equals(flow.getKind())) {
            if (flow.getLifecycleEntries() == null || flow.getLifecycleEntries().isEmpty())
                throw new BizException("event 至少需要一个 lifecycleEntries");
            for (Map.Entry<String, String> e : flow.getLifecycleEntries().entrySet()) {
                if (!LIFECYCLES.contains(e.getKey()))
                    throw new BizException("未知生命周期: " + e.getKey());
                requireNode(byId, e.getValue(), "lifecycle " + e.getKey());
            }
        }

        // 每个节点的出边必须指向存在的节点
        for (FlowModel.FlowNode node : flow.getNodes()) {
            switch (node.getType()) {
                case "showText", "action" -> requireOptional(byId, node.getNext(), node.getId() + ".next");
                case "showMenu" -> {
                    if (node.getOptions() == null || node.getOptions().isEmpty())
                        throw new BizException("showMenu " + node.getId() + " 缺少 options");
                    Set<Integer> sels = new HashSet<>();
                    for (FlowModel.MenuOption o : node.getOptions()) {
                        requireNode(byId, o.getNext(), "option.next");
                        if (!sels.add(o.getSelection()))
                            throw new BizException("showMenu " + node.getId() + " selection 重复: " + o.getSelection());
                    }
                }
                case "showYesNo" -> {
                    requireNode(byId, node.getYesNext(), node.getId() + ".yesNext");
                    requireNode(byId, node.getNoNext(), node.getId() + ".noNext");
                }
                case "input" -> {
                    if (node.getVar() == null || !JAVA_IDENT.matcher(node.getVar()).matches())
                        throw new BizException("input " + node.getId() + " var 非法: " + node.getVar());
                    requireNode(byId, node.getNext(), node.getId() + ".next");
                }
                case "condition" -> {
                    if (node.getExpression() == null || node.getExpression().isBlank())
                        throw new BizException("condition " + node.getId() + " 缺少 expression");
                    ExpressionSanitizer.assertSafe(node.getExpression(), "condition " + node.getId());
                    requireNode(byId, node.getTrueNext(), node.getId() + ".trueNext");
                    requireNode(byId, node.getFalseNext(), node.getId() + ".falseNext");
                }
                case "end" -> { /* 终点，无出边 */ }
                default -> throw new BizException("未处理节点类型: " + node.getType());
            }
            if ("action".equals(node.getType()) && node.getStatements() != null) {
                for (String stmt : node.getStatements())
                    ExpressionSanitizer.assertSafe(stmt, "action " + node.getId());
            }
        }

        if (flow.getVars() != null) {
            for (String key : flow.getVars().keySet())
                if (!JAVA_IDENT.matcher(key).matches())
                    throw new BizException("var 名非法: " + key);
        }
    }

    private static void requireNode(Map<String, FlowModel.FlowNode> byId, String id, String label) {
        if (id == null || id.isBlank()) throw new BizException(label + " 不能为空");
        if (!byId.containsKey(id)) throw new BizException(label + " 指向不存在的节点: " + id);
    }

    private static void requireOptional(Map<String, FlowModel.FlowNode> byId, String id, String label) {
        if (id != null && !id.isBlank()) requireNode(byId, id, label);
    }
}
