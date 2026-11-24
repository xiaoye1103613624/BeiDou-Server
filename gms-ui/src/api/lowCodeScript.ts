import axios from 'axios';

/** 低代码脚本模型（与后端 FlowModel 对齐）。 */
export interface FlowNode {
  id: string;
  type: 'showText' | 'showMenu' | 'showYesNo' | 'input' | 'action' | 'condition' | 'end';
  label?: string;
  next?: string;
  text?: string;
  prompt?: string;
  var?: string;
  numeric?: boolean;
  speaker?: number;
  method?: string;
  nextLevel?: boolean;
  levelRouting?: boolean;
  yesNext?: string;
  noNext?: string;
  options?: Array<{ label: string; next: string; selection: number }>;
  statements?: string[];
  expression?: string;
  trueNext?: string;
  falseNext?: string;
  endMethod?: string;
}

export interface FlowModel {
  schemaVersion: number;
  kind: 'npc' | 'quest' | 'reactor' | 'event';
  targetKey: string;
  scriptName?: string;
  fallbackTarget?: string;
  entry: string;
  endEntry?: string;
  lifecycleEntries?: Record<string, string>;
  vars?: Record<string, string>;
  nodes: FlowNode[];
}

export interface DeployResult {
  deployed: boolean;
  targetPath: string;
  previousHash: string;
  newHash: string;
  backupPath: string;
  generatedJs: string;
  gitCommit: string;
  strategy: string;
  warnings: string[];
}

/**
 * 信封由 src/api/interceptor.ts:34-39 自动包装成 { requestId, data }，
 * 命中后端 SubmitBody<T>。切勿手动再包一层 submit()，否则双层包装导致后端 data 字段全空。
 * （2026-11-23 修复：此前手动 submit() 是「请求基本都报错」的首要根因。）
 */

export function previewFlow(model: FlowModel) {
  return axios.post('/script/v1/preview', model);
}

export function deployFlow(payload: {
  source: 'model' | 'content';
  model?: FlowModel;
  content?: string;
  scriptType: string;
  path?: string;
  expectedHash?: string;
  previewOnly: boolean;
  reloadAfter: boolean;
}) {
  return axios.post('/script/v1/deploy', payload);
}

export function reloadScript(scriptType: string) {
  return axios.post('/script/v1/reload', { scriptType });
}

export function readScriptHash(path: string) {
  return axios.post('/script/v1/hash', { path });
}

/** 读取脚本目录树（复用 /file/v1/tree，白名单 scripts/scripts-zh-CN）。 */
export function scriptTree(currentKey: string) {
  return axios.post('/file/v1/tree', { currentKey });
}

/** 读取已有脚本文件内容（复用 /file/v1/tree/read；返回时前端需回填 hash）。 */
export function readScriptFile(currentKey: string, title: string) {
  return axios.post('/file/v1/tree/read', { currentKey, title });
}

/** 反向解析：把已有 .js 脚本的对话流解析成 FlowModel（后端 /script/v1/parse）。 */
export function parseScript(currentKey: string, title: string) {
  return axios.post('/script/v1/parse', { currentKey, title });
}

/** 另存为新文件（后端 /script/v1/save-as）。 */
export function saveAsScript(payload: { sourceKey: string; sourceTitle: string; newName: string; content: string; kind: string }) {
  return axios.post('/script/v1/save-as', payload);
}

/** 新建空脚本（后端 /script/v1/create）。 */
export function createScript(payload: { fileName: string; kind: string }) {
  return axios.post('/script/v1/create', payload);
}

/** 删除脚本（后端 /script/v1/delete，走备份不硬删）。 */
export function deleteScript(payload: { currentKey: string; title: string }) {
  return axios.post('/script/v1/delete', payload);
}

export const EMPTY_FLOW: FlowModel = {
  schemaVersion: 1,
  kind: 'npc',
  targetKey: '9000000',
  entry: 'n_start',
  vars: {},
  nodes: [
    { id: 'n_start', type: 'showText', text: '欢迎来到#b明珠港#k！', method: 'sendNext', next: 'n_end' },
    { id: 'n_end', type: 'end', method: 'dispose' },
  ],
};
