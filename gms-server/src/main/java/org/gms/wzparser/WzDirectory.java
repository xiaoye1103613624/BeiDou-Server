package org.gms.wzparser;

import org.gms.wzparser.tools.WzType;

/**
 * 最小占位类：仅满足 WzObject.setName 中 instanceof/调用的编译依赖。
 * img 单文件解析不走 WzDirectory 逻辑（整包 WZ 目录遍历才需要）。
 */
public class WzDirectory extends WzObject {
    public WzDirectory(String name, WzType type, WzObject parent) {
        super(name, type, parent);
    }

    public boolean existDirectory(String name) {
        return false;
    }

    public boolean existImage(String name) {
        return false;
    }

    @Override
    public WzObject deepClone(WzObject parent) {
        return new WzDirectory(name, type, parent);
    }
}
