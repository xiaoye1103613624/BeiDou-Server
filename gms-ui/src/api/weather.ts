import axios from 'axios';

/**
 * 天气系统管理 API — 对接 org.gms.controller.WeatherController（/weather/v1/**）。
 *
 * 信封说明（见 src/api/interceptor.ts）：
 * - POST body 会被拦截器自动包成 { requestId, data }，
 *   正好命中后端 SubmitBody<T>（weatherConfigService.save*(request.getData())）。
 * - 唯一例外是 overrideSet：后端用 @RequestBody Map<String,Object> 直收自由字段，
 *   因此这里手动组装 { requestId, ...字段 } 并用 transformRequest 阻止拦截器二次包装。
 * - 后端 {v} 版本占位取 ApiConstant.LATEST = "v1"。
 */

// ---------- 类型（字段与 org.gms.dao.entity.*DO 逐一对齐） ----------

/** org.gms.dao.entity.WeatherRegionDO（表 weather_region） */
export interface WeatherRegionRecord {
  id?: number;
  regionName: string;
  /** 强制天空 profileId（0-8），null = 参与随机 roll。 */
  forcedProfile?: number | null;
  /** 夜间染色 0xRRGGBB。 */
  tintRgb?: number | null;
  /** 9 个 profile 权重倍数，逗号分隔 CSV。 */
  biasCsv?: string;
  enabled?: number;
  remark?: string;
  createTime?: string;
  updateTime?: string;
}

/** org.gms.dao.entity.WeatherSeasonWeightDO（表 weather_season_weight） */
export interface WeatherSeasonWeightRecord {
  id?: number;
  /** SPRING | SUMMER | AUTUMN | WINTER（org.gms.server.weather.WeatherService.Season） */
  season: string;
  profileId: number;
  weight: number;
  createTime?: string;
  updateTime?: string;
}

/** org.gms.dao.entity.WeatherMapRegionDO（表 weather_map_region） */
export interface WeatherMapRegionRecord {
  id?: number;
  mapId: number;
  regionName: string;
  remark?: string;
  createTime?: string;
  updateTime?: string;
}

/** org.gms.dao.entity.WeatherOverrideDO（表 weather_override） */
export interface WeatherOverrideRecord {
  id?: number;
  scope?: string;
  profileId?: number | null;
  timeMinute?: number | null;
  bareSky?: number | null;
  /** 到期时间戳（毫秒）。 */
  expireAt?: number | null;
  enabled?: number;
  remark?: string;
  createTime?: string;
  updateTime?: string;
}

/** GET /weather/v1/state → WeatherConfigService.state() 的 LinkedHashMap。 */
export interface WeatherStateResult {
  clock: string;
  timeOverridden: boolean;
  season: string;
  sky: string;
  skyOverridden: boolean;
  bareSky: boolean;
  overrideRemainingSecs: number;
  regions: number;
  seasonWeights: number;
  mapRegions: number;
  overrideRecords: number;
}

/**
 * override/set 的自由参数（org.gms.controller.WeatherController#overrideSet）。
 * holdMs 缺省 1 小时（后端 asLong 默认值）。
 */
export interface WeatherOverrideSetParams {
  profileId?: number | null;
  /** 游戏时刻，0-1439 分钟（后端 WeatherService.setTime(minuteOfDay)）。 */
  timeMinute?: number | null;
  bareSky?: boolean;
  holdMs?: number;
  remark?: string;
}

// ---------- region ----------

export function getRegionList() {
  return axios.get<WeatherRegionRecord[]>('/weather/v1/region/list');
}

export function saveRegion(data: WeatherRegionRecord) {
  return axios.post('/weather/v1/region/save', data);
}

export function deleteRegion(id: number) {
  return axios.delete(`/weather/v1/region/delete/${id}`);
}

// ---------- seasonWeight ----------

export function getSeasonWeightList() {
  return axios.get<WeatherSeasonWeightRecord[]>(
    '/weather/v1/seasonWeight/list'
  );
}

export function saveSeasonWeight(data: WeatherSeasonWeightRecord) {
  return axios.post('/weather/v1/seasonWeight/save', data);
}

export function deleteSeasonWeight(id: number) {
  return axios.delete(`/weather/v1/seasonWeight/delete/${id}`);
}

// ---------- mapRegion ----------

export function getMapRegionList() {
  return axios.get<WeatherMapRegionRecord[]>('/weather/v1/mapRegion/list');
}

export function saveMapRegion(data: WeatherMapRegionRecord) {
  return axios.post('/weather/v1/mapRegion/save', data);
}

export function deleteMapRegion(id: number) {
  return axios.delete(`/weather/v1/mapRegion/delete/${id}`);
}

// ---------- override ----------

export function getOverrideList() {
  return axios.get<WeatherOverrideRecord[]>('/weather/v1/override/list');
}

/**
 * 后端签名：@RequestBody(required=false) Map<String,Object>，字段平铺（profileId/
 * timeMinute/bareSky/holdMs/remark）。拦截器默认会把 body 包进 {requestId,data:{...}}，
 * 这里用 transformRequest 组装自由 Map，避免二次包装导致后端取不到字段。
 */
export function setOverride(params: WeatherOverrideSetParams) {
  return axios.post('/weather/v1/override/set', params, {
    transformRequest: [
      (data: WeatherOverrideSetParams) =>
        JSON.stringify({
          requestId: `web-${Date.now()}`,
          ...data,
        }),
    ],
  });
}

export function clearOverride() {
  return axios.post('/weather/v1/override/clear');
}

// ---------- reload / state ----------

export function reloadWeather() {
  return axios.post('/weather/v1/reload');
}

export function getWeatherState() {
  return axios.get<WeatherStateResult>('/weather/v1/state');
}

// ---------- timing ----------
// 后端 WeatherController 已落地 GET /weather/v1/timing、POST /weather/v1/timing/save
// （2026-11-18 V1.9.10，实测 Controller.java:106/113），字段契约一致。
// 字段：day_length_minutes / roll_interval_minutes / broadcast_interval_seconds。

/** 天气频率参数。 */
export interface WeatherTimingRecord {
  /** 一天（游戏昼夜循环）时长，分钟。 */
  day_length_minutes: number;
  /** 区域天空随机 roll 间隔，分钟。 */
  roll_interval_minutes: number;
  /** 在线玩家天气广播间隔，秒。 */
  broadcast_interval_seconds: number;
}

export function getTiming() {
  return axios.get<WeatherTimingRecord>('/weather/v1/timing');
}

export function saveTiming(data: WeatherTimingRecord) {
  return axios.post('/weather/v1/timing/save', data);
}

// ---------- intensity（现实化强度：0轻/1中/2强）----------

/** org.gms.dao.entity.WeatherIntensityConfigDO */
export interface WeatherIntensityRecord {
  id?: number;
  clear_intensity: number;
  rain_intensity: number;
  snow_intensity: number;
  overcast_intensity: number;
  storm_intensity: number;
  blizzard_intensity: number;
  leaves_intensity: number;
  blossom_intensity: number;
  sandstorm_intensity: number;
  enabled?: number;
  remark?: string;
}

export function getIntensity() {
  return axios.get<{
    config: WeatherIntensityRecord | null;
    version: number;
    intensities: number[];
  }>('/weather/v1/intensity/get');
}

export function saveIntensity(data: WeatherIntensityRecord) {
  return axios.post('/weather/v1/intensity/save', data);
}

export function resetIntensity() {
  return axios.post('/weather/v1/intensity/reset');
}
