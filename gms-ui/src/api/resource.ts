import axios from 'axios';

/** 统一资源管理 API：路径、图片、资源类型视图与共用关系。 */
export interface ResourceCategoryView {
  id: string;
  label: string;
  aliases: string[];
  clientDirs: string[];
  businesses: string[];
}

export interface ResourceDescribeResult {
  category: string;
  objectId: number;
  aliases: string[];
  clientDirs: string[];
  businesses: string[];
  localExists: boolean;
  url: string;
}

export interface ResourceInfo {
  root: string;
  legacyItemIconsDir: string;
  clientDataConfigured: boolean;
  clientDataPath: string;
  providers: Array<{ name: string; enabled: boolean }>;
}

const base = '/resource/v1';

export function getResourceInfo() {
  return axios.get<any, { data: ResourceInfo }>(`${base}/info`);
}

export function getResourcePath() {
  return axios.get<any, { data: Record<string, unknown> }>(`${base}/path`);
}

export function setResourcePath(path: string) {
  return axios.post<any, { data: Record<string, unknown> }>(`${base}/path`, {
    data: path,
  });
}

export function validateResourcePath(path: string) {
  return axios.post<any, { data: Record<string, unknown> }>(
    `${base}/path/validate`,
    { data: path }
  );
}

export function listResourceDirectories(path: string) {
  return axios.post<any, { data: Array<{ name: string; path: string }> }>(
    `${base}/path/listDirectories`,
    { data: path }
  );
}

export function getResourceCategories(view: 'canonical' | 'client' | 'business') {
  return axios.get<any, { data: ResourceCategoryView[] }>(`${base}/categories`, {
    params: { view },
  });
}

export function describeResource(category: string, objectId: number) {
  return axios.get<any, { data: ResourceDescribeResult }>(
    `${base}/describe/${encodeURIComponent(category)}/${objectId}`
  );
}

export function ensureResourceIcon(
  category: string,
  objectId: number,
  force = false
) {
  return axios.post<any, { data: Record<string, unknown> }>(
    `${base}/icon/ensure`,
    { data: { category, objectId, force } }
  );
}
