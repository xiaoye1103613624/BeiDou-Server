// 组队副本(PQ)链路管理 API（后端 PartyQuestController，2026-12-08 重构）
import axios from 'axios';

export interface PQChainVO {
  chainKey: string;
  nameZh: string;
  entryMap?: number | null;
  stageCount: number;
  stageMaps: number[];
  bossMobs: number[];
  hasBoss: boolean;
  timeLimitMin: number;
  rewardNpc: string;
  rewardItems: number[];
  dailyLimit: number;
  enabled: boolean;
}

export function getPQChains() { return axios.get<PQChainVO[]>('/partyQuest/v1/getChains'); }
export function setPQChainConfig(data: Record<string, any>) { return axios.post('/partyQuest/v1/setConfig', data); }
export function getPQVisits(data: Record<string, any>) { return axios.post<Array<Record<string, any>>>('/partyQuest/v1/getVisits', data); }
export function getPQTargetList() {
  return axios.get<Array<{ level: string; name: string; size: string; note: string; status: string }>>('/partyQuest/v1/getTargetList');
}
