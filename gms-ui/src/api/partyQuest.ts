// 组队副本(PQ)管理 API（后端 PartyQuestController，2026-12-08）
import axios from 'axios';

export interface PQTypeVO {
  type: string;
  nameZh: string;
  mapId?: number | null;
  mapName?: string;
  hasBoss: boolean;
  dailyLimit: number;
  enabled: boolean;
}

export function getPQTypes() { return axios.get<PQTypeVO[]>('/partyQuest/v1/getTypes'); }
export function getPQTargetList() {
  return axios.get<Array<{ level: string; name: string; size: string; note: string; status: string }>>('/partyQuest/v1/getTargetList');
}
export function setPQConfig(data: Record<string, any>) { return axios.post('/partyQuest/v1/setConfig', data); }
export function getPQVisits(data: Record<string, any>) { return axios.post<Array<Record<string, any>>>('/partyQuest/v1/getVisits', data); }
export function getPQRewards(pqType?: string) { return axios.get<Array<Record<string, any>>>('/partyQuest/v1/getRewards', { params: { pqType } }); }
export function savePQReward(data: Record<string, any>) { return axios.post('/partyQuest/v1/saveReward', data); }
export function deletePQReward(data: { id: number }) { return axios.post('/partyQuest/v1/deleteReward', data); }
