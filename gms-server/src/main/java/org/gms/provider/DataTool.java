/*
	This file is part of the OdinMS Maple Story Server
    Copyright (C) 2008 Patrick Huy <patrick.huy@frz.cc>
		       Matthias Butz <matze@odinms.de>
		       Jan Christian Meyer <vimes@odinms.de>

    This program is free software: you can redistribute it and/or modify
    it under the terms of the GNU Affero General Public License as
    published by the Free Software Foundation version 3 as published by
    the Free Software Foundation. You may not use, modify or distribute
    this program under any other version of the GNU Affero General Public
    License.

    This program is distributed in the hope that it will be useful,
    but WITHOUT ANY WARRANTY; without even the implied warranty of
    MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
    GNU Affero General Public License for more details.

    You should have received a copy of the GNU Affero General Public License
    along with this program.  If not, see <http://www.gnu.org/licenses/>.
*/
package org.gms.provider;

import org.gms.provider.wz.DataType;

import java.awt.*;

public class DataTool {
    public static String getString(Data data) {
        return ((String) data.getData());
    }

    public static String getString(Data data, String def) {
        if (data == null || data.getData() == null) {
            return def;
        } else {
            return ((String) data.getData());
        }
    }

    public static String getString(String path, Data data) {
        return getString(data.getChildByPath(path));
    }

    public static String getString(String path, Data data, String def) {
        return getString(data.getChildByPath(path), def);
    }

    public static double getDouble(Data data) {
        return (Double) data.getData();
    }

    public static float getFloat(Data data) {
        return (Float) data.getData();
    }

    public static int getInt(Data data) {
        if (data == null || data.getData() == null) {
            return 0;// DEF?
        }
        Object raw = data.getData();
        if (raw instanceof Integer) {
            return (Integer) raw;
        }
        // 2026-11-30 V技能公式字段（如 cooltime="220-4*x"）是 STRING，
        // 旧代码强转 Integer 会抛 ClassCastException 中止 wz 加载任务。
        // 通用读取无法带 level 求值，返回 0；精确求值走 parseEval。
        if (raw instanceof String) {
            String dd = (String) raw;
            try {
                return Integer.parseInt(dd.endsWith("%") ? dd.substring(0, dd.length() - 1) : dd);
            } catch (NumberFormatException ignored) {
                return 0;
            }
        }
        return 0;
    }

    public static int getInt(String path, Data data) {
        return getInt(data.getChildByPath(path));
    }

    public static int getIntConvert(Data data) {
        if (data == null) {
            return 0;
        }
        if (data.getType() == DataType.STRING) {
            String dd = getString(data);
            if (dd == null) {
                return 0;
            }
            if (dd.endsWith("%")) {
                dd = dd.substring(0, dd.length() - 1);
            }
            try {
                return Integer.parseInt(dd);
            } catch (NumberFormatException nfe) {
                // 2026-11-30 V技能公式（如 cooltime="220-4*x"）无 level 上下文，
                // 通用读取无法求值，返回 0 兜底；精确求值走 parseEval(path,data,level,def)。
                return 0;
            }
        } else {
            return getInt(data);
        }
    }

    public static int getIntConvert(Data data, int def) {
        if (data == null) {
            return def;
        }
        if (data.getType() == DataType.STRING) {
            String dd = getString(data);
            if (dd.endsWith("%")) {
                dd = dd.substring(0, dd.length() - 1);
            }
            try {
                return Integer.parseInt(dd);
            } catch (NumberFormatException nfe) {
                return def;
            }
        } else {
            return getInt(data, def);
        }
    }

    public static int getIntConvert(String path, Data data) {
        Data d = data.getChildByPath(path);
        if (d == null) {
            return 0;
        }
        if (d.getType() == DataType.STRING) {
            String dd = getString(d);
            if (dd == null) {
                return 0;
            }
            if (dd.endsWith("%")) {
                dd = dd.substring(0, dd.length() - 1);
            }
            try {
                return Integer.parseInt(dd);
            } catch (NumberFormatException nfe) {
                // 2026-11-30 V技能公式字段（如 "220-4*x"）通用读取无法求值，返回 0 兜底；
                // 需 level 精确求值时用 parseEval(path,data,level,def)。
                return 0;
            }
        } else {
            return getInt(d);
        }
    }

    /**
     * 2026-11-30 V技能(4xxxxxxx)公式求值：把 data 中变量 x 替换为 level 后交给 CaltechEval 求值。
     * 对齐 197 MapleStatEffectFactory.parseEval(String,int)（:30-48）；纯新增方法，旧 getIntConvert
     * 重载一律不动，爆炸半径限定在显式调用本方法的 V 技能路径。
     */
    public static int parseEval(String data, int level, int def) {
        if (data == null || data.isEmpty()) {
            return def;
        }
        String expr = data.toLowerCase().replace("x", String.valueOf(level));
        if (expr.charAt(0) == '-') {
            if (expr.length() > 1 && (expr.charAt(1) == 'u' || expr.charAt(1) == 'd')) {
                expr = "n(" + expr.substring(1) + ")";
            } else {
                expr = "n" + expr.substring(1);
            }
        } else if (expr.charAt(0) == '=') {
            expr = expr.substring(1);
        }
        if (expr.endsWith(")%")) {
            expr = expr.substring(0, expr.length() - 1) + "/100";
        }
        try {
            return (int) new org.gms.util.CaltechEval(expr).evaluate();
        } catch (RuntimeException e) {
            return def;
        }
    }

    /** 从 data 的 path 子节点读字符串公式并求值；非 STRING 子节点走普通 getIntConvert。 */
    public static int parseEval(String path, Data data, int level, int def) {
        if (data == null) {
            return def;
        }
        Data d = data.getChildByPath(path);
        if (d == null) {
            return def;
        }
        if (d.getType() != DataType.STRING) {
            return getInt(d, def);
        }
        return parseEval(getString(d), level, def);
    }

    public static int getInt(Data data, int def) {
        if (data == null || data.getData() == null) {
            return def;
        } else if (data.getType() == DataType.STRING) {
            String dd = getString(data);
            if (dd == null) {
                return def;
            }
            if (dd.endsWith("%")) {
                dd = dd.substring(0, dd.length() - 1);
            }
            try {
                return Integer.parseInt(dd);
            } catch (NumberFormatException nfe) {
                // 2026-11-30 V技能公式字段（如 cooltime="220-4*x"）通用读取无法带 level 求值，
                // 返回 def 兜底；精确求值走 parseEval(path,data,level,def)。此 NFE 曾导致 wz 加载任务中止、服务端启动失败。
                return def;
            }
        } else {
            Object numData = data.getData();
            if (numData instanceof Integer) {
                return (Integer) numData;
            } else if (numData instanceof Short) {
                return (Short) numData;
            } else if (numData instanceof Long) {
                return ((Long) numData).intValue();
            }
            return def;
        }
    }

    public static int getInt(String path, Data data, int def) {
        if (data==null) {
            return def;
        }
        return getInt(data.getChildByPath(path), def);
    }

    public static int getIntConvert(String path, Data data, int def) {
        Data d = data.getChildByPath(path);
        if (d == null) {
            return def;
        }
        if (d.getType() == DataType.STRING) {
            try {
                return Integer.parseInt(getString(d));
            } catch (NumberFormatException nfe) {
                nfe.printStackTrace();
                return def;
            }
        } else {
            return getInt(d, def);
        }
    }

    public static Integer getInteger(String path, Data data) {
        Data child = data.getChildByPath(path);
        if (child == null || child.getData() == null) {
            return null;
        } else if (child.getType() == DataType.STRING) {
            return Integer.parseInt(getString(child));
        } else {
            Object numData = child.getData();
            return ((Number) numData).intValue();
        }
    }

    public static int getInteger(String path, Data data, int def) {
        Integer val = getInteger(path, data);
        return val == null ? def : val;
    }

    public static Short getShort(String path, Data data) {
        Data child = data.getChildByPath(path);
        if (child == null || child.getData() == null) {
            return null;
        } else if (child.getType() == DataType.STRING) {
            return Short.parseShort(getString(child));
        } else {
            Object numData = child.getData();
            return ((Number) numData).shortValue();
        }
    }

    public static short getShort(String path, Data data, short def) {
        Short val = getShort(path, data);
        return val == null ? def : val;
    }

    public static Long getLong(String path, Data data) {
        Data child = data.getChildByPath(path);
        if (child == null || child.getData() == null) {
            return null;
        } else if (child.getType() == DataType.STRING) {
            return Long.parseLong(getString(child));
        } else {
            Object numData = child.getData();
            return ((Number) numData).longValue();
        }
    }

    public static long getLong(String path, Data data, long def) {
        Long val = getLong(path, data);
        return val == null ? def : val;
    }

    public static Point getPoint(Data data) {
        return ((Point) data.getData());
    }

    public static Point getPoint(String path, Data data) {
        return getPoint(data.getChildByPath(path));
    }

    public static Point getPoint(String path, Data data, Point def) {
        final Data pointData = data.getChildByPath(path);
        if (pointData == null) {
            return def;
        }
        return getPoint(pointData);
    }

    public static String getFullDataPath(Data data) {
        String path = "";
        DataEntity myData = data;
        while (myData != null) {
            path = myData.getName() + "/" + path;
            myData = myData.getParent();
        }
        return path.substring(0, path.length() - 1);
    }

    public static String getAttributeValue(Data data,String name) {
        return data.getAttributeValue(name);
    }
    public static String getAttributeValue(Data data,String name,String def) {
        String val = getAttributeValue(data,name);
        return val == null ? def : val;
    }
    public static int getAttributeValueInt(Data data,String name,int def) {
        String val = getAttributeValue(data,name);
        return val == null ? def : Integer.parseInt(val);
    }
}
