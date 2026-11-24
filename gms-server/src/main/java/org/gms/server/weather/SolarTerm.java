package org.gms.server.weather;

import java.time.LocalDate;

/**
 * 二十四节气（2026-11-23 V2 P1）。
 *
 * <p>公历近似：每个节气用固定"月/日"锚点，误差 ≤1 天（真实节气按太阳黄经，
 * 每年浮动 1 天；游戏用途无需天文精度）。顺序即传统次序，ordinal 可作 wire/DB 值。
 *
 * <p>纯函数、无状态：按 LocalDate 推导，重启后自动一致，与 season/clock 同源。
 */
public enum SolarTerm {
    LICHUN(2, 4), YUSHUI(2, 19), JINGZHE(3, 5), CHUNFEN(3, 20),
    QINGMING(4, 5), GUYU(4, 20), LIXIA(5, 5), XIAOMAN(5, 21),
    MANGZHONG(6, 6), XIAZHI(6, 21), XIAOSHU(7, 7), DASHU(7, 23),
    LIQIU(8, 7), CHUSHU(8, 23), BAILU(9, 7), QIUFEN(9, 23),
    HANLU(10, 8), SHUANGJIANG(10, 23), LIDONG(11, 7), XIAOXUE(11, 22),
    DAXUE(12, 7), DONGZHI(12, 21), XIAOHAN(1, 5), DAHAN(1, 20);

    private final int month;
    private final int day;

    SolarTerm(int month, int day) {
        this.month = month;
        this.day = day;
    }

    public int month() { return month; }
    public int day() { return day; }

    /** 节气序号 1..24（0 保留给"不限"）。 */
    public int id() { return ordinal() + 1; }

    /** 公历近似：取当月内已过的最近锚点。 */
    public static SolarTerm current(LocalDate date) {
        if (date == null) date = LocalDate.now();
        SolarTerm best = DAHAN; // 年初默认（1/1..1/4 落在小寒前，归入大寒周期）
        for (SolarTerm t : values()) {
            if (t.month < date.getMonthValue()) best = t;
            else if (t.month == date.getMonthValue() && t.day <= date.getDayOfMonth()) best = t;
        }
        return best;
    }

    public static SolarTerm current() {
        return current(LocalDate.now());
    }

    /** 节气归入四季（用于防冲突：冷季禁雪反推等）。 */
    public WeatherService.Season season() {
        int m = month;
        if (m == 12 || m <= 2) return WeatherService.Season.WINTER;
        if (m <= 5) return WeatherService.Season.SPRING;
        if (m <= 8) return WeatherService.Season.SUMMER;
        return WeatherService.Season.AUTUMN;
    }
}
