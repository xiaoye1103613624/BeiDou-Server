// 野外 Boss 服务端统一管理 API（后端 WildBossController，2026-12-07）。
import axios from 'axios';

export interface WildBossDefVO {
  defKey: string;
  name: string;
  category: string;
  mobId: number;
  mapId: number;
  baseIntervalSec: number;
  spawnStrategy: string;
  announce: boolean;
}

export interface WildBossStateVO {
  worldId: number;
  channelId: number;
  defKey: string;
  name: string;
  category: string;
  mobId: number;
  mapId: number;
  status: 'ALIVE' | 'DEAD' | 'DISABLED';
  mobObjectId: number;
  hp: number;
  maxHp: number;
  nextSpawnAt: number;
  lastKillAt: number;
  lastKillerCid: number;
  lastKillerName: string;
  baseIntervalSec: number;
  effectiveIntervalSec: number;
}

export interface WildBossMatrixVO {
  worlds: number[];
  worldNames: Record<string, string>;
  worldId: number;
  channels: number[];
  timeRate: number;
  rows: {
    defKey: string; name: string; category: string; mobId: number; mapId: number;
    level: number; maxHp: number;
    baseIntervalSec: number; effectiveIntervalSec: number;
    cells: Record<string, {
      status: 'ALIVE' | 'DEAD' | 'DISABLED'; hp: number; maxHp: number;
      nextSpawnAt: number; lastKillAt: number; lastKillerName: string; mobObjectId: number;
    }>;
    hasDead: boolean; allDisabled: boolean;
  }[];
}

export interface WildBossBatchReq {
  worldId: number;
  channels?: number[];
  defKeys?: string[];
  deadOnly?: boolean;
  /** 精确目标（新模式）：前端勾选的 (defKey, channelId) 列表。 */
  targets?: { defKey: string; channelId: number }[];
}

export interface WildBossOpReq {
  worldId: number;
  channelId: number;
  defKey: string;
  seconds?: number;
  enabled?: boolean;
}

export interface KillParticipant {
  cid: number;
  name: string;
  damage: number;
  mvp: boolean;
}

export interface WildBossKillRow {
  id: number;
  worldId: number;
  channelId: number;
  defKey: string;
  mobId: number;
  killerCid?: number;
  killerName?: string;
  partyId?: number;
  killedAt: string;
  respawnAt?: string;
  participants: KillParticipant[];
}

export interface WildBossKillReq {
  worldId?: number;
  channelId?: number;
  defKey?: string;
  killerCid?: number;
  killerName?: string;
  partyId?: number;
  mvp?: boolean;
  from?: string;
  to?: string;
  offset: number;
  limit: number;
}

// 说明：项目 axios 拦截器自动把 config.data 包成 { requestId, data }，这里直接传 data。
export function getWildBossDefs() {
  return axios.get<WildBossDefVO[]>('/wildBoss/v1/getDefList');
}

export function getWildBossStates() {
  return axios.get<WildBossStateVO[]>('/wildBoss/v1/getStateList');
}

export function getWildBossMatrix(worldId: number) {
  return axios.get<WildBossMatrixVO>('/wildBoss/v1/getMatrix', { params: { worldId } });
}

export function wildBossBatchSpawn(data: WildBossBatchReq) {
  return axios.post<number>('/wildBoss/v1/batchSpawn', data);
}

export function isWildBossManagerEnabled() {
  return axios.get<boolean>('/wildBoss/v1/enabled');
}

export function wildBossSpawnNow(data: WildBossOpReq) {
  return axios.post('/wildBoss/v1/spawnNow', data);
}

export function wildBossDelay(data: WildBossOpReq) {
  return axios.post('/wildBoss/v1/delay', data);
}

export function wildBossSetEnabled(data: WildBossOpReq) {
  return axios.post('/wildBoss/v1/setEnabled', data);
}

export function wildBossSetInterval(data: WildBossOpReq) {
  return axios.post('/wildBoss/v1/setInterval', data);
}

export function getWildBossKills(data: WildBossKillReq) {
  return axios.post<WildBossKillRow[]>('/wildBoss/v1/getKillList', data);
}
