import axios from 'axios';

/** 天气×元素倍率规则（2026-11-23）。对齐 WeatherElementRuleDO。 */
export interface WeatherElementRule {
  id?: number;
  /** 0..8=天气id, 9=夜晚 */
  skyId: number;
  /** 0=NEUTRAL 2=FIRE 3=ICE 4=LIGHTING 5=POISON 6=HOLY 7=DARKNESS */
  element: number;
  /** 0=玩家技能 1=怪物承受 2=怪物攻击 */
  scope: number;
  multiplier: number;
  enabled?: number;
  remark?: string;
  createTime?: string;
  updateTime?: string;
}

export function listWeatherElementRules() {
  return axios.get<WeatherElementRule[]>('/weatherElement/v1/list');
}

export function saveWeatherElementRule(data: WeatherElementRule) {
  return axios.post('/weatherElement/v1/save', data);
}

export function deleteWeatherElementRule(id: number) {
  return axios.delete(`/weatherElement/v1/delete/${id}`);
}

export function reloadWeatherElementRules() {
  return axios.post('/weatherElement/v1/reload');
}
