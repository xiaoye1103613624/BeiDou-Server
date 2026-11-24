package org.gms.scripting.lowcode;

import org.gms.exception.BizException;

import java.util.regex.Pattern;

/**
 * action.statements / condition.expression 的白名单校验。
 * 只允许脚本注入对象（cm/qm/rm/em/eim/im）的方法调用与纯 JS 表达式，
 * 拒绝 Java.type / import / require / process / eval / Function 等可逃逸到宿主的构造。
 */
public final class ExpressionSanitizer {
    private static final Pattern DENIED = Pattern.compile(
            "(?i)\\b(Java\\.type|import\\s*\\(|require\\s*\\(|process\\b|eval\\s*\\(|new\\s+Function|" +
            "java\\.lang|Packages\\b|__proto__|constructor\\s*\\(|setTimeout|setInterval)\\b?");
    private static final Pattern ALLOWED_ROOT = Pattern.compile(
            "^\\s*(var|let|const|return|if|else|for|while|switch|case|break|continue|\\}|\\)|" +
            "cm\\.|qm\\.|rm\\.|em\\.|eim\\.|im\\.|player\\.|chr\\.|map\\.|" +
            "[A-Za-z_$][A-Za-z0-9_$\\.]*\\s*(=|\\(|\\+|\\-|\\*|/|%|!|<|>|&|\\||\\?|:|;|\\)|,|\\]))");

    private ExpressionSanitizer() {}

    public static void assertSafe(String expr, String where) {
        if (expr == null || expr.isBlank()) return;
        if (DENIED.matcher(expr).find())
            throw new BizException(where + " 含被禁止的表达式（Java.type/import/require/process/eval 等）");
        String[] lines = expr.split(";");
        for (String raw : lines) {
            String line = raw.trim();
            if (line.isEmpty()) continue;
            if (!ALLOWED_ROOT.matcher(line).find())
                throw new BizException(where + " 含不被允许的语句: " + line);
        }
    }
}
