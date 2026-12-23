package org.gms.service;

import org.gms.provider.Data;
import org.gms.provider.DataProvider;
import org.gms.provider.DataProviderFactory;
import org.gms.provider.DataTool;
import org.gms.provider.wz.WZFiles;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 游戏助手出没地区 ×N：按 mobId 统计每个地图的刷怪点数量（2026-12-21）。
 * 数据源：WZ Map.img 各地图的 life 节点（type=m 为怪物）。懒加载缓存，遍历一次。
 */
public final class MobMapCountService {
    private static final Map<Integer, Map<Integer, Integer>> cache = new ConcurrentHashMap<>();
    private static volatile boolean loaded = false;

    private MobMapCountService() {}

    /** 返回 mobId 在指定 mapId 的刷怪点数量（0=无）。 */
    public static int count(int mobId, int mapId) {
        ensureLoaded();
        Map<Integer, Integer> m = cache.get(mobId);
        return m == null ? 0 : m.getOrDefault(mapId, 0);
    }

    /** 返回 mobId 的所有地图刷怪数量（mapId→count）。 */
    public static Map<Integer, Integer> countsFor(int mobId) {
        ensureLoaded();
        Map<Integer, Integer> m = cache.get(mobId);
        return m == null ? Collections.emptyMap() : m;
    }

    private static void ensureLoaded() {
        if (loaded) return;
        synchronized (MobMapCountService.class) {
            if (loaded) return;
            try {
                DataProvider provider = DataProviderFactory.getDataProvider(WZFiles.MAP);
                // 地图在 Map/Map0~Map9/<9位>.img 子目录里（MapFactory.getMapName 范式）。
                // 遍历每个子目录的 getFiles()，不能用根目录 getFiles()（那是 Map0~Map9 目录名）。
                java.util.List<Data> mapImages = new java.util.ArrayList<>();
                for (org.gms.provider.DataDirectoryEntry sub : provider.getRoot().getSubdirectories()) {
                    for (org.gms.provider.DataFileEntry file : sub.getFiles()) {
                        String digits = file.getName().replaceAll("[^0-9]", "");
                        if (digits.length() < 5) continue;
                        Data mapImg = provider.getData(sub.getName() + "/" + file.getName());
                        if (mapImg != null) mapImages.add(mapImg);
                    }
                }
                // 兼容根目录直接放 .img 的布局。
                for (org.gms.provider.DataFileEntry file : provider.getRoot().getFiles()) {
                    String digits = file.getName().replaceAll("[^0-9]", "");
                    if (digits.length() < 5) continue;
                    Data mapImg = provider.getData(file.getName());
                    if (mapImg != null) mapImages.add(mapImg);
                }
                for (Data mapImg : mapImages) {
                    String digits = mapImg.getName().replaceAll("[^0-9]", "");
                    if (digits.length() < 5) continue;
                    int mapId;
                    try { mapId = Integer.parseInt(digits); } catch (NumberFormatException e) { continue; }
                    Data life = mapImg.getChildByPath("life");
                    if (life == null) continue;
                    for (Data l : life.getChildren()) {
                        String type = DataTool.getString("type", l, "");
                        if (!"m".equals(type)) continue;  // 只统计怪物
                        int mobId = DataTool.getInt("id", l, 0);
                        if (mobId <= 0) continue;
                        cache.computeIfAbsent(mobId, k -> new ConcurrentHashMap<>())
                            .merge(mapId, 1, Integer::sum);
                    }
                }
            } catch (Exception e) {
                org.slf4j.LoggerFactory.getLogger(MobMapCountService.class)
                    .warn("[MobMapCount] load failed: {}", e.getMessage());
            }
            loaded = true;
        }
    }
}
