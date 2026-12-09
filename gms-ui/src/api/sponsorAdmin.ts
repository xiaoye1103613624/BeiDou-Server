import axios from 'axios';

export interface GiftBagRecord {
  id?: number;
  name: string;
  remark?: string;
  rewardJson?: string;
  exchangeMode?: number; // 1永久 2限时
  exchangeStart?: string;
  exchangeEnd?: string;
  sponsorPrice?: number;
  enabled?: number;
  createBy?: string;
}
export const listGiftBags = () => axios.get<GiftBagRecord[]>('/giftbag/v1/list');
export const saveGiftBag = (data: GiftBagRecord) => axios.post<GiftBagRecord>('/giftbag/v1/save', data);
export const deleteGiftBag = (id: number) => axios.delete(`/giftbag/v1/delete/${id}`);
export const toggleGiftBag = (id: number) => axios.post(`/giftbag/v1/toggle/${id}`);

export interface CdkBatchRecord {
  id?: number;
  batchName?: string;
  rechargeAmount?: number;
  rewardJson?: string;
  giftBagId?: number;
  exchangeStart?: string;
  exchangeEnd?: string;
  maxExchange?: number;
  totalCount?: number;
  usedCount?: number;
  remark?: string;
  enabled?: number;
  createTime?: string;
}
export interface CdkCodeRecord {
  id?: number; batchId?: number; code?: string; status?: number;
  maxExchange?: number; exchangeCount?: number; remark?: string;
}
export const listCdkBatches = () => axios.get<CdkBatchRecord[]>('/cdk/v1/listBatches');
export const createCdkBatch = (data: Record<string, unknown>) =>
  axios.post<CdkBatchRecord[]>('/cdk/v1/createBatch', data);
export const listCdkCodes = (batchId: number) =>
  axios.get<CdkCodeRecord[]>('/cdk/v1/listCodes', { params: { batchId } });

export interface AccountSummary {
  accountId: number; accountName: string; total: number;
  characters: { characterId: number; characterName: string; total: number }[];
}
export const listSponsorAccounts = () => axios.get<AccountSummary[]>('/sponsor-admin/v1/accounts');
export const getSponsorSummary = (accountId: number, characterId: number | null, period: string) =>
  axios.get<{ period: string; total: number; count: number; rows: Record<string, unknown>[] }>(
    '/sponsor-admin/v1/summary', { params: { accountId, characterId, period } });
export const getAccountLedger = (accountId: number) =>
  axios.get('/sponsor-admin/v1/accountLedger', { params: { accountId } });
export const getCharacterLedger = (characterId: number) =>
  axios.get('/sponsor-admin/v1/characterLedger', { params: { characterId } });
export const getSponsorAudit = (params: { accountId?: number; characterId?: number; action?: string }) =>
  axios.get('/sponsor-admin/v1/audit', { params });

export const deleteCdkBatch = (id: number) => axios.delete(`/cdk/v1/deleteBatch/${id}`);
