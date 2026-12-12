package org.gms.server.beauty;

import org.gms.config.GameConfig;

/**
 * 美容院槽位容量配置。
 *
 * <p>容量来自服务端动态配置 {@code server.beauty_capacity}（GameConfig，DB 可热更），
 * 缺省 60；硬上限 60（与协议 writeByte + 客户端本地数组一致，防止配置超大导致数据包越界）。
 * 下限 0（配置成 0 表示关闭美容院槽位，客户端取到 0 个不报错）。
 *
 * <p>客户端兼容约定：服务端容量从大改小时，客户端只取 "服务端下发 count 与本地 MAX 的较小值"，
 * 因此服务端可安全缩容；本类把下发值夹在 [0, HARD_CAP] 内。
 */
public final class BeautyConfig {
    private BeautyConfig() {}

    /** 缺省容量（配置缺失/非法时回退）。 */
    public static final int DEFAULT_CAPACITY = 60;
    /** 硬上限：协议与客户端数组上限，配置再大也夹到这里。 */
    public static final int HARD_CAP = 60;

    /** 当前生效容量，夹在 [0, HARD_CAP]。 */
    public static int capacity() {
        int v;
        try {
            v = GameConfig.getServerInt("beauty_capacity");
        } catch (Exception e) {
            v = DEFAULT_CAPACITY;
        }
        // GameConfig.getServerInt 在键缺失时返回 0；0/负数视为"未有效配置"，回退缺省 60，
        // 避免部署后未加 DB 配置项就把美容院关掉。要关闭可用一个明确的小值语义另议。
        if (v <= 0) {
            return DEFAULT_CAPACITY;
        }
        return Math.min(v, HARD_CAP);
    }
}
