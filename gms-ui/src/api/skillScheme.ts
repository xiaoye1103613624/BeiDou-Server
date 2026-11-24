// 技改方案管理 API（后端 SkillSchemeController，2026-11-23）
// 拦截器自动把 POST body 包成 { requestId, data } 并解包 ResultBody.data。
import axios from 'axios';

export interface SkillScheme {
  id?: number;
  name: string;
  kind: 'CLIENT_BASELINE' | 'EDITABLE';
  baselineId?: number | null;
  parentId?: number | null;
  active?: number;
  locked?: number;
  sourceDir?: string | null;
  contentHash?: string | null;
  remark?: string | null;
  createTime?: string;
  updateTime?: string;
}

export interface FieldMeta {
  key: string;
  label: string;
}

/** entry（本版字段表）：skillId → level → 字段名 → 值 */
export type SchemeEntries = Record<string, Record<string, Record<string, number>>>;

/** diff：skillId → level → 字段名 → [基线值, 本版值] */
export type SchemeDiff = Record<string, Record<string, Record<string, [number | null, number | null]>>>;

export function listSchemes() {
  return axios.get<SkillScheme[]>('/skillScheme/v1/list');
}
export function fieldMeta() {
  return axios.get<FieldMeta[]>('/skillScheme/v1/fieldMeta');
}
export function skillNames() {
  return axios.get<Record<string, string>>('/skillScheme/v1/skillNames');
}
export interface SkillTreeNode {
  id: number;
  name: string;
  desc: string;
  jobGroup: string;
  jobLabel: string;
  tier: number;
  maxLevel: number;
}
/** 技能树元数据（大职业/几转/描述/maxLevel） */
export function skillTree() {
  return axios.get<SkillTreeNode[]>('/skillScheme/v1/skillTree');
}
export function initBaseline(sourceDir: string, force = false) {
  return axios.post<SkillScheme>('/skillScheme/v1/initBaseline', { sourceDir, force });
}
export function scanSource(sourceDir: string) {
  return axios.get<{
    ok: boolean;
    message?: string;
    resolvedRoot?: string;
    skillRoot?: string;
    fileCount?: number;
    files: { path: string; name: string; size: number }[];
  }>('/skillScheme/v1/scanSource', { params: { sourceDir } });
}
export function copyScheme(sourceId: number, newName: string) {
  return axios.post<SkillScheme>('/skillScheme/v1/copy', { sourceId, newName });
}
export function updateEntry(schemeId: number, skillId: number, level: number, fields: Record<string, number>) {
  return axios.post('/skillScheme/v1/updateEntry', { schemeId, skillId, level, fields });
}
export function diffScheme(schemeId: number) {
  return axios.get<SchemeDiff>(`/skillScheme/v1/diff/${schemeId}`);
}
export function activateScheme(schemeId: number) {
  return axios.post<{ diffSkills: number }>('/skillScheme/v1/activate', { schemeId });
}

/**
 * 方案明细读取：当前后端无独立 get 接口，复用 diff 反推本版字段不完整。
 * 首版以「初始化快照 JSON」提供完整字段：通过 /diff/{id} 的『全量模式』由前端组装。
 * 为实现简单且直观，这里新增后端 /entries/{id} 的约定调用（见 SkillSchemeController.getEntries）。
 */
export function getEntries(schemeId: number) {
  return axios.get<SchemeEntries>(`/skillScheme/v1/entries/${schemeId}`);
}
