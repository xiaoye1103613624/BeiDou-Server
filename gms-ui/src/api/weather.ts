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
  /** 2026-11-23: 墙钟对照 / 夜色强度 / 等价指令（旧版 gms-ui 体验） */
  wallClock?: string;
  nightLevel?: number;
  equivalentCommand?: string;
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
 * 2026-11-23: 即时切换请求（语义同 !weather，对应 POST /weather/v1/apply）。
 */
export interface WeatherApplyParams {
  auto?: boolean;
  /** keep | day | dusk | night | dawn | midnight | clock | release */
  time?: string;
  /** HH:MM，time=clock 时使用 */
  clock?: string;
  /** keep | clear|rain|snow|overcast|storm|blizzard|leaves|blossom|sandstorm | release */
  sky?: string;
  /** true=瞬间切换（默认）；false=淡入 */
  snap?: boolean;
}

/** 即时切换后的状态（旧版 status 契约）。 */
export interface WeatherQuickStatus {
  clock: string;
  wallClock: string;
  nightLevel: number;
  timeFrozen: boolean;
  skyForced: boolean;
  bareSky: boolean;
  skyId: number;
  skyName: string;
  skyNameZh: string;
  equivalentCommand: string;
  timeOptions: { value: string; label: string }[];
  skyOptions: { value: string; label: string }[];
}

// ---------- 2026-11-23 即时切换（上一代 gms-ui 体验移植）----------

/**
 * 后端用自由 Map 直收，flat 字段；transformRequest 避免拦截器二次包装。
 * 注意：axios 0.24 覆盖 transformRequest 后不再自动补 Content-Type，若不显式指定，
 * 会带上默认的 application/x-www-form-urlencoded，Spring @RequestBody Map 无对应
 * HttpMessageConverter → 415 HttpMediaTypeNotSupportedException。显式声明 JSON。
 */
export function applyWeather(params: WeatherApplyParams) {
  return axios.post('/weather/v1/apply', params, {
    headers: { 'Content-Type': 'application/json' },
    transformRequest: [
      // 拦截器会先把 data 包成 {requestId, data: params}，transformRequest 收到的是
      // 包装后的对象；必须从 data.data 取回原始参数展开，否则后端顶层读不到 sky/time。
      (wrapped: any) => {
        const params = wrapped && wrapped.data ? wrapped.data : wrapped;
        return JSON.stringify({ requestId: `web-${Date.now()}`, ...params });
      },
    ],
  });
}

export function getWeatherQuickStatus() {
  return axios.get<WeatherQuickStatus>('/weather/v1/quick/status');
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
    // 同 applyWeather：覆盖 transformRequest 后须显式声明 JSON，否则 415。
    headers: { 'Content-Type': 'application/json' },
    transformRequest: [
      // 同 applyWeather：拦截器先包装，须从 data.data 取回原始参数。
      (wrapped: any) => {
        const params = wrapped && wrapped.data ? wrapped.data : wrapped;
        return JSON.stringify({ requestId: `web-${Date.now()}`, ...params });
      },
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

/** 2026-11-23 V2：季节/节气/时段/天体/现象强度 只读总览。 */
export interface WeatherV2Status {
  season: string;
  solarTerm: string;
  solarTermId: number;
  timeBand: number;      // 0凌晨 1早 2中 3晚夜
  minuteOfDay: number;
  nightLevel: number;
  gameDate: number;      // MMdd
  seasonCold: boolean;
  sky: number;
  elements: number[];
}
export function getWeatherV2Status() {
  return axios.get<WeatherV2Status>('/weather/v1/v2/status');
}

/** 2026-12-20：写入 EL_* 现象强度（0..3）并广播全服 0x3742。 */
export function saveV2Elements(elements: number[]) {
  return axios.post('/weather/v1/v2/elements/save', { elements });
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
  clearIntensity: number;
  rainIntensity: number;
  snowIntensity: number;
  overcastIntensity: number;
  stormIntensity: number;
  blizzardIntensity: number;
  leavesIntensity: number;
  blossomIntensity: number;
  sandstormIntensity: number;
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

// ---------- element rules（天气×元素倍率规则，后端 WeatherElementController）----------
// org.gms.dao.entity.WeatherElementRuleDO（表 weather_element_rule）
// 唯一键 (skyId, element, scope)。skyId 0..8=天空，9=夜晚伪天空；
// scope 0=玩家技能 / 1=怪物承受 / 2=怪物攻击；element=Element 枚举序号。

export interface WeatherElementRuleRecord {
  id?: number;
  skyId: number;
  element: number;
  scope: number;
  /** 倍率（BigDecimal → number）。 */
  multiplier: number;
  enabled?: number;
  remark?: string;
  createTime?: string;
  updateTime?: string;
}

/** GET /weatherElement/v1/list */
export function getElementRules() {
  return axios.get<WeatherElementRuleRecord[]>('/weatherElement/v1/list');
}

/** POST /weatherElement/v1/save（拦截器自动包 {requestId,data} → SubmitBody） */
export function saveElementRule(data: WeatherElementRuleRecord) {
  return axios.post('/weatherElement/v1/save', data);
}

/** DELETE /weatherElement/v1/delete/{id}（自由 body，避免拦截器包裹） */
export function deleteElementRule(id: number) {
  return axios.delete(`/weatherElement/v1/delete/${id}`);
}

/** POST /weatherElement/v1/reload（热重载规则） */
export function reloadElementRules() {
  return axios.post('/weatherElement/v1/reload');
}
