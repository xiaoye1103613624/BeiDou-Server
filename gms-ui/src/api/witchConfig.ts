// 魔女森林 / 突破石配置 Web 管理 API（后端 WitchConfigController，2026-11-21）。
import axios from 'axios';

// ---------- types（字段与后端 DO camelCase 对齐） ----------

export interface WitchRewardRecord {
  id?: number;
  poolType: number;       // 0=普通50池, 1=高级100池
  itemId: number;
  qty: number;
  weight: number;
  grade: number;          // 0..4，4=特殊奖励
  effectiveFrom?: string; // 'HH:mm:ss'（后端 null 归一为 undefined）
  effectiveTo?: string;
  enabled: number;
  sortOrder?: number;
  remark?: string;
}

export interface BreakthroughTierRecord {
  id?: number;
  itemId: number;
  /** 后端待补：道具名称；缺失时前端显示 '-' */
  itemName?: string;
  successRate: number;    // 0..100
  delta: number;          // 破功值增量
  effectiveFrom?: string;
  effectiveTo?: string;
  enabled: number;
  sortOrder?: number;
  remark?: string;
}

export interface WitchActivityConfigRecord {
  id?: number;
  cost50: number;
  cost100: number;
  tenDrawCount: number;
  miracleFrom?: string; // 'HH:mm:ss'
  miracleTo?: string;
  cycleMinutes: number;        // 时段轮换周期（分钟）
  endAt?: string;              // 活动截止时间 ISO（NULL=常驻，前端归一为 undefined）
  enabled: number;
  remark?: string;
}

export interface WitchReloadState {
  activeRewards: number;
  activeTiers: number;
  hasConfig: boolean;
  cycleMinutes: number;
}

// ---------- 奖项 ----------
export function listWitchRewards() {
  return axios.get<WitchRewardRecord[]>('/witchConfig/v1/reward/list');
}
export function saveWitchReward(data: WitchRewardRecord) {
  return axios.post('/witchConfig/v1/reward/save', data);
}
export function deleteWitchReward(id: number) {
  return axios.delete(`/witchConfig/v1/reward/delete/${id}`);
}

// ---------- 档位 ----------
export function listBreakthroughTiers() {
  return axios.get<BreakthroughTierRecord[]>('/witchConfig/v1/tier/list');
}
export function saveBreakthroughTier(data: BreakthroughTierRecord) {
  return axios.post('/witchConfig/v1/tier/save', data);
}
export function deleteBreakthroughTier(id: number) {
  return axios.delete(`/witchConfig/v1/tier/delete/${id}`);
}

// ---------- 全局配置（单行） ----------
export function getWitchConfig() {
  return axios.get<WitchActivityConfigRecord | null>('/witchConfig/v1/config/get');
}
export function saveWitchConfig(data: WitchActivityConfigRecord) {
  return axios.post('/witchConfig/v1/config/save', data);
}
export function deleteWitchConfig(id: number) {
  return axios.delete(`/witchConfig/v1/config/delete/${id}`);
}

// ---------- reload（含时段过滤 + 重建轮换定时器） ----------
export function reloadWitchConfig() {
  return axios.post<WitchReloadState>('/witchConfig/v1/reload');
}
