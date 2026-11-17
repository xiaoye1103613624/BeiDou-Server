package org.gms.server.setitem;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/** 套装定义（缓存对象），从 xy 分支照搬（无 combat.stat 依赖）。 */
public class SetDefinition {
    public int setId;
    public String setName = "";
    public int completeCount;
    public boolean enabled = true;
    /** 是否有 DB 覆盖记录；s9 以 DB 为唯一权威，加载后恒 true */
    public boolean fromDb;
    public final Set<Integer> itemIds = new HashSet<>();
    public final Map<Integer, SetBonus> tiers = new HashMap<>();
}
