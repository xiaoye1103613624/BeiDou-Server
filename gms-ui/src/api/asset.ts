import axios from 'axios';

export type AssetCategory = string;

export interface AssetProviderInfo {
  name: string;
  enabled: boolean;
}

export interface AssetInfoResult {
  root: string;
  legacyItemIconsDir?: string;
  clientDataConfigured: boolean;
  clientDataPath?: string;
  providers: AssetProviderInfo[];
}

export interface AssetEnsurePayload {
  category?: string;
  ids?: number[];
  idFrom?: number;
  idTo?: number;
  fromCatalog?: boolean;
  force?: boolean;
  /** fromCatalog 时单次最多处理多少个 ID（mob/npc 上万，避免超时）。 */
  limit?: number;
}

export interface AssetEnsureResult {
  category: string;
  force: boolean;
  requested: number;
  cached: number;
  skipped: number;
  failed: number;
  iconUrlBackfilled?: number;
  durationMs: number;
  root?: string;
  message?: string;
}

/** Resource hub info (auth not required for info/resolve). */
export function getAssetInfo() {
  return axios.get<AssetInfoResult>('/asset/v1/info');
}

/** 批量补齐任务提交响应：立即返回 taskId，进度用 getEnsureStatus 轮询。 */
export interface AssetEnsureSubmitResult {
  taskId: string;
}

/** 任务进度/结果快照。 */
export interface AssetEnsureStatusResult {
  taskId: string;
  status: 'RUNNING' | 'SUCCEEDED' | 'FAILED';
  done: number;
  total: number;
  message: string;
  result?: AssetEnsureResult | null;
}

/** Batch ensure icons：异步提交，立即返回 taskId。 */
export function ensureAssets(payload: AssetEnsurePayload) {
  return axios.post<AssetEnsureSubmitResult>('/asset/v1/ensure', payload, { timeout: 30000 });
}

/** Fill only missing icons：异步提交。 */
export function ensureMissingAssets(payload: AssetEnsurePayload) {
  return axios.post<AssetEnsureSubmitResult>('/asset/v1/ensureMissing', payload, { timeout: 30000 });
}

/** 查询批量补齐任务进度。 */
export function getEnsureStatus(taskId: string) {
  return axios.get<AssetEnsureStatusResult>(`/asset/v1/ensure/status/${encodeURIComponent(taskId)}`, {
    timeout: 15000,
  });
}
