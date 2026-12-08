// 每日礼物奖励配置 Web 管理 API（后端 DailyGiftConfigController，2026-11-24）。
// 请求/响应信封由 src/api/interceptor.ts 统一包装（POST body 自动包 {requestId,data}）。
import axios from 'axios';

export interface DailyGiftRewardRecord {
  id?: number;
  day: number;      // 1..28
  itemId: number;   // 奖励道具 ID
  /** 后端待补：道具名称；缺失时前端显示 '-' */
  itemName?: string;
  count: number;    // 道具数量
  mesos: number;    // 额外金币
  remark?: string;
  createTime?: string;
  updateTime?: string;
}

export interface DailyGiftReloadState {
  dayCount: number;
  dbBacked: boolean;
  loaded: boolean;
}

export function listDailyGiftRewards() {
  return axios.get<DailyGiftRewardRecord[]>('/dailyGiftConfig/v1/list');
}

export function saveDailyGiftReward(data: DailyGiftRewardRecord) {
  return axios.post('/dailyGiftConfig/v1/save', data);
}

export function saveDailyGiftRewardsBatch(data: DailyGiftRewardRecord[]) {
  return axios.post('/dailyGiftConfig/v1/saveBatch', data);
}

export function reloadDailyGiftConfig() {
  return axios.post<DailyGiftReloadState>('/dailyGiftConfig/v1/reload');
}
