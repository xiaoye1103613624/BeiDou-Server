// 远征 Boss 完整信息管理 API（后端 ExpeditionBossController，2026-12-08）
import axios from 'axios';

export interface ExpeditionTypeVO {
  type: string;
  nameZh: string;
  group: 'BOSS' | 'PQ';
  mapId?: number | null;
  mapName?: string;
  minSize: number;
  maxSize: number;
  minLevel: number;
  maxLevel: number;
  registrationMinutes: number;
  dailyLimit: number;
}

export interface UsageRow {
  characterId: number;
  characterName: string;
  bossType: string;
  weekly: boolean;
  used: number;
  limit: number | null;
}

export interface Participant {
  cid: number;
  name: string;
  damage: number;
  ratio: number;
  isMvp: boolean;
  inParty: boolean;
}

export interface KillRow {
  id: number;
  worldId: number;
  channelId: number;
  expeditionType: string;
  bossMobId: number;
  bossName: string;
  leaderCid?: number;
  leaderName?: string;
  startAt: string;
  killAt: string;
  durationMs: number;
  participantCount: number;
  partyMemberCount: number;
  killerCid?: number;
  killerName?: string;
  mvpCid?: number;
  mvpName?: string;
  mvpDamage: number;
  totalDamage: number;
  damageDetail: string;
}

export interface EventRow {
  id: number;
  worldId: number;
  channelId: number;
  expeditionType: string;
  characterId: number;
  characterName: string;
  eventType: string;
  detail: string;
  eventAt: string;
}

export interface OpRow {
  id: number;
  operator: string;
  opType: string;
  expeditionType: string;
  targetCid?: number;
  detail: string;
  opAt: string;
}

export interface StatRow {
  key: string;
  count: number;
  avgDurationMs: number;
  minDurationMs: number;
  maxDurationMs: number;
  avgParticipants: number;
}

export function getExpeditionTypes() {
  return axios.get<ExpeditionTypeVO[]>('/expeditionBoss/v1/getTypes');
}
export function getMissingExpeditionBosses() {
  return axios.get<Array<{ name: string; note: string; mobId: string }>>('/expeditionBoss/v1/getMissingBosses');
}
export function setExpeditionDailyLimit(data: { type: string; limit: number }) {
  return axios.post('/expeditionBoss/v1/setDailyLimit', data);
}
export function getExpeditionUsage(data: Record<string, any>) {
  return axios.post<UsageRow[]>('/expeditionBoss/v1/getUsage', data);
}
export function resetExpeditionUsage(data: { cid: number; bossType: string; weekly?: boolean }) {
  return axios.post('/expeditionBoss/v1/resetUsage', data);
}
export function getExpeditionKillLog(data: Record<string, any>) {
  return axios.post<KillRow[]>('/expeditionBoss/v1/getKillLog', data);
}
export function getExpeditionEvents(data: Record<string, any>) {
  return axios.post<EventRow[]>('/expeditionBoss/v1/getEvents', data);
}
export function getExpeditionOps(data: Record<string, any>) {
  return axios.post<OpRow[]>('/expeditionBoss/v1/getOps', data);
}
export function getExpeditionStats(groupBy: string, from?: string, to?: string) {
  return axios.get<StatRow[]>('/expeditionBoss/v1/getStats', { params: { groupBy, from, to } });
}
