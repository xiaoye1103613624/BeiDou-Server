// 每日签到奖励配置 Web 管理 API（后端 DailyCheckinConfigController，2026-11-24）。
// 请求/响应信封由 src/api/interceptor.ts 统一包装（POST body 自动包 {requestId,data}）。
import axios from 'axios';

export interface DailyCheckinRewardRecord {
  id?: number;
  day: number;           // 1..28
  iconItemId: number;    // 展示图标道具 ID
  mesos: number;         // 额外金币
  grantsJson: string;    // [{"itemId":2000000,"qty":5}]，空数组表示只发 mesos
  remark?: string;
  createTime?: string;
  updateTime?: string;
}

export interface DailyCheckinReloadState {
  dayCount: number;
  dbBacked: boolean;     // true=当前快照来自 DB；false=回退 Java 常量表
  loaded: boolean;
}

export function listDailyCheckinRewards() {
  return axios.get<DailyCheckinRewardRecord[]>('/dailyCheckinConfig/v1/list');
}

export function saveDailyCheckinReward(data: DailyCheckinRewardRecord) {
  return axios.post('/dailyCheckinConfig/v1/save', data);
}

export function saveDailyCheckinRewardsBatch(data: DailyCheckinRewardRecord[]) {
  return axios.post('/dailyCheckinConfig/v1/saveBatch', data);
}

export function reloadDailyCheckinConfig() {
  return axios.post<DailyCheckinReloadState>('/dailyCheckinConfig/v1/reload');
}
