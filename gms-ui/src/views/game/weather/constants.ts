/**
 * 天气系统前端常量表。
 *
 * ⚠️ id 只 append 不重排 — 与后端源码逐字对齐：
 * - WEATHER_PROFILES: org.gms.server.weather.WeatherProfile（9 个，id 即 wire 值；
 *   SANDSTORM(8) 是注释明确"Appended, never inserted"的追加项）。
 * - WEATHER_REGIONS: org.gms.server.weather.WeatherRegion 枚举名（weather_region.
 *   region_name / weather_map_region.region_name 的合法值；WeatherPalette 与之同名一一对应）。
 * - WEATHER_SEASONS: org.gms.server.weather.WeatherService.Season（SPRING/SUMMER/AUTUMN/WINTER）。
 */

/** 天空 profile：value = 后端 WeatherProfile.id()（wire 值）。 */
export const WEATHER_PROFILES: { id: number; name: string }[] = [
  { id: 0, name: 'clear' },
  { id: 1, name: 'rain' },
  { id: 2, name: 'snow' },
  { id: 3, name: 'overcast' },
  { id: 4, name: 'storm' },
  { id: 5, name: 'blizzard' },
  { id: 6, name: 'leaves' },
  { id: 7, name: 'blossom' },
  { id: 8, name: 'sandstorm' },
];

/** 天气区域名（WeatherRegion 枚举名，顺序 = 枚举声明序；DEFAULT 兜底在最后）。 */
export const WEATHER_REGIONS: string[] = [
  'EL_NATH',
  'RIEN',
  'MUSHROOM_SHRINE',
  'ELLINIA',
  'PERION',
  'KERNING_CITY',
  'SHOWA',
  'ORBIS',
  'MU_LUNG',
  'ARIANT',
  'SLEEPYWOOD',
  'AQUA_ROAD',
  'LEAFRE',
  'LUDIBRIUM',
  'FLORINA',
  'AMORIA',
  'LITH_HARBOUR',
  'MAGATIA',
  'NAUTILUS',
  'HENESYS',
  'EREVE',
  'TEMPLE_OF_TIME',
  'ELLIN_FOREST',
  'NEW_LEAF_CITY',
  'FORMOSA',
  'ZIPANGU',
  'DEFAULT',
];

export const WEATHER_SEASONS: string[] = [
  'SPRING',
  'SUMMER',
  'AUTUMN',
  'WINTER',
];

/** override 快捷时刻 → timeMinute（0-1439，后端 setTime 的 minuteOfDay）。 */
export const QUICK_TIMES: { key: string; minute: number | null }[] = [
  { key: 'dawn', minute: 6 * 60 },
  { key: 'day', minute: 12 * 60 },
  { key: 'dusk', minute: 18 * 60 },
  { key: 'night', minute: 23 * 60 },
];

export function profileNameById(id?: number | null): string {
  if (id == null) return '-';
  const p = WEATHER_PROFILES.find((item) => item.id === id);
  return p ? p.name : `#${id}`;
}

/** 'HH:MM' → 分钟数；非法返回 null。 */
export function clockToMinute(clock: string): number | null {
  const m = /^(\d{1,2}):(\d{2})$/.exec(clock.trim());
  if (!m) return null;
  const h = Number(m[1]);
  const min = Number(m[2]);
  if (h > 23 || min > 59) return null;
  return h * 60 + min;
}

/** 分钟数 → 'HH:MM'。 */
export function minuteToClock(minute?: number | null): string {
  if (minute == null || minute < 0 || minute > 1439) return '-';
  const h = Math.floor(minute / 60);
  const m = minute % 60;
  return `${String(h).padStart(2, '0')}:${String(m).padStart(2, '0')}`;
}

/** 秒数 → '1h 23m 45s' 风格倒计时文本。 */
export function formatCountdown(secs: number): string {
  if (!Number.isFinite(secs) || secs <= 0) return '-';
  const h = Math.floor(secs / 3600);
  const m = Math.floor((secs % 3600) / 60);
  const s = Math.floor(secs % 60);
  if (h > 0) return `${h}h ${m}m ${s}s`;
  if (m > 0) return `${m}m ${s}s`;
  return `${s}s`;
}
