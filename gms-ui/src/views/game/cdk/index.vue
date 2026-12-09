<template>
  <div class="container">
    <Breadcrumb />
    <a-card class="general-card" :title="$t('cdk.title')">
      <a-alert style="margin-bottom:12px" type="info">{{ $t('cdk.tip') }}</a-alert>
      <a-space style="margin-bottom:12px">
        <a-button type="primary" @click="openCreate">{{ $t('cdk.create') }}</a-button>
        <a-button @click="load">{{ $t('button.search') }}</a-button>
      </a-space>
      <a-table row-key="id" :loading="loading" :data="rows" :pagination="{ pageSize: 20 }" :bordered="{ cell: true }">
        <template #columns>
          <a-table-column title="ID" data-index="id" :width="70" />
          <a-table-column :title="$t('cdk.name')" data-index="batchName" />
          <a-table-column :title="$t('cdk.amount')" data-index="rechargeAmount" />
          <a-table-column :title="$t('cdk.bag')" data-index="giftBagId">
            <template #cell="{ record }">{{ record.giftBagId > 0 ? record.giftBagId : $t('cdk.noBag') }}</template>
          </a-table-column>
          <a-table-column :title="$t('cdk.count')">
            <template #cell="{ record }">{{ record.usedCount }}/{{ record.totalCount }}</template>
          </a-table-column>
          <a-table-column :title="$t('cdk.maxExchange')" data-index="maxExchange" />
          <a-table-column :title="$t('cdk.remark')" data-index="remark" />
          <a-table-column :title="$t('cdk.codes')">
            <template #cell="{ record }"><a-button size="mini" @click="showCodes(record.id)">{{ $t('cdk.viewCodes') }}</a-button></template>
          </a-table-column>
          <a-table-column :title="$t('cdk.operate')">
            <template #cell="{ record }">
              <a-popconfirm :content="$t('cdk.delete.confirm')" @confirm="doDeleteBatch(record.id)">
                <a-button size="mini" status="danger">{{ $t('button.delete') }}</a-button>
              </a-popconfirm>
            </template>
          </a-table-column>
        </template>
      </a-table>
    </a-card>
    <a-modal v-model:visible="dialog" :title="$t('cdk.create')" @ok="submit" @cancel="dialog=false" width="760px">
      <a-form ref="formRef" :model="form" :rules="rules" layout="vertical">
        <a-form-item :label="$t('cdk.name')" field="batchName" required>
          <a-input v-model="form.batchName" />
        </a-form-item>
        <a-form-item :label="$t('cdk.amount')" field="rechargeAmount">
          <a-input-number v-model="form.rechargeAmount" :min="0" style="width:100%" />
        </a-form-item>
        <a-form-item :label="$t('cdk.bag')" field="giftBagId">
          <a-select v-model="form.giftBagId" style="width:100%" allow-clear :placeholder="$t('cdk.bag.select')">
            <a-option :value="0">{{ $t('cdk.noBag') }}</a-option>
            <a-option v-for="b in filteredBags" :key="b.id" :value="b.id">#{{ b.id }} - {{ b.name }}{{ b.exchangeMode === 1 ? '（永久）' : '' }}</a-option>
          </a-select>
          <span class="help">{{ $t('cdk.bag.tip') }}</span>
        </a-form-item>
        <a-form-item :label="$t('cdk.count')" field="count" required>
          <a-input-number v-model="form.count" :min="1" :max="10000" style="width:100%" />
        </a-form-item>
        <a-form-item :label="$t('cdk.maxExchange')" field="maxExchange" required>
          <a-input-number v-model="form.maxExchange" :min="1" style="width:100%" />
        </a-form-item>
        <a-form-item :label="$t('cdk.start')" field="exchangeStart">
          <a-date-picker v-model="startDate" show-time format="YYYY-MM-DD HH:mm:ss"
                         style="width:100%" @change="onStartChange" />
        </a-form-item>
        <a-form-item :label="$t('cdk.end')" field="exchangeEnd">
          <a-date-picker v-model="endDate" show-time format="YYYY-MM-DD HH:mm:ss"
                         style="width:100%" @change="onEndChange" />
        </a-form-item>
        <a-form-item :label="$t('cdk.remark')" field="remark"><a-input v-model="form.remark" /></a-form-item>
        <a-form-item :label="$t('cdk.reward')">
          <a-space direction="vertical" style="width:100%">
            <a-space>
              <span>{{ $t('giftbag.nx') }}</span><a-input-number v-model="reward.nx" :min="0" @change="formToJson" />
              <span>{{ $t('giftbag.maple') }}</span><a-input-number v-model="reward.maple" :min="0" @change="formToJson" />
              <span>{{ $t('giftbag.meso') }}</span><a-input-number v-model="reward.meso" :min="0" @change="formToJson" />
            </a-space>
            <div v-for="(it, idx) in reward.items" :key="idx" style="display:flex;gap:8px;align-items:center">
              <a-input-number v-model="it.id" :min="0" :placeholder="$t('giftbag.itemId')" @change="formToJson" />
              <a-input-number v-model="it.qty" :min="0" :placeholder="$t('giftbag.qty')" @change="formToJson" />
              <a-input-number v-model="it.period" :min="0" :placeholder="$t('giftbag.period')" @change="formToJson" />
              <a-button size="mini" status="danger" @click="reward.items.splice(idx,1);formToJson()">{{ $t('button.delete') }}</a-button>
            </div>
            <a-button size="mini" @click="reward.items.push({id:0,qty:1,period:0})">{{ $t('giftbag.addItem') }}</a-button>
          </a-space>
        </a-form-item>
        <a-form-item :label="$t('cdk.reward')">
          <a-textarea v-model="form.rewardJson" :rows="3" @change="jsonToForm" />
          <span class="help">{{ $t('giftbag.json.sync') }}</span>
        </a-form-item>
      </a-form>
    </a-modal>
    <a-modal v-model:visible="codeDialog" :title="$t('cdk.codes')" width="700px" :footer="false">
      <a-table row-key="id" :data="codes" :pagination="{ pageSize: 20 }" :bordered="{ cell: true }">
        <template #columns>
          <a-table-column title="ID" data-index="id" :width="60" />
          <a-table-column :title="$t('cdk.code')" data-index="code" />
          <a-table-column :title="$t('cdk.exchanged')" data-index="exchangeCount" />
          <a-table-column :title="$t('cdk.status')" data-index="status" />
        </template>
      </a-table>
    </a-modal>
  </div>
</template>
<script setup lang="ts">
import { ref, reactive, computed, onMounted } from 'vue';
import { Message } from '@arco-design/web-vue';
import { useI18n } from 'vue-i18n';
import dayjs from 'dayjs';
import Breadcrumb from '@/components/breadcrumb/index.vue';
import { createCdkBatch, deleteCdkBatch, listCdkBatches, listCdkCodes, listGiftBags, GiftBagRecord, CdkBatchRecord, CdkCodeRecord } from '@/api/sponsorAdmin';
const { t } = useI18n();
const loading = ref(false);
const rows = ref<CdkBatchRecord[]>([]);
const dialog = ref(false);
const codeDialog = ref(false);
const codes = ref<CdkCodeRecord[]>([]);
const bags = ref<GiftBagRecord[]>([]);
const formRef = ref();
const startDate = ref<any>(null);
const endDate = ref<any>(null);
interface RewardItem { id: number; qty: number; period: number }
const reward = reactive<{ nx: number; maple: number; meso: number; items: RewardItem[] }>({ nx: 0, maple: 0, meso: 0, items: [] });
const form = reactive<{ batchName: string; rechargeAmount: number; giftBagId: number; count: number;
  maxExchange: number; exchangeStart: string; exchangeEnd: string; remark: string; rewardJson: string }>({
  batchName: '', rechargeAmount: 0, giftBagId: 0, count: 1, maxExchange: 1,
  exchangeStart: '', exchangeEnd: '', remark: '', rewardJson: '',
});
/** 严格包含过滤：礼包区间必须落在当前 CDK 区间内（与后端 validateBagWithinRange 口径一致） */
const filteredBags = computed(() => {
  const s = form.exchangeStart ? new Date(form.exchangeStart).getTime() : null;
  const e = form.exchangeEnd ? new Date(form.exchangeEnd).getTime() : null;
  const cdkLimited = s !== null || e !== null;
  return bags.value.filter((b: GiftBagRecord) => {
    if (b.enabled === 0) return false;
    if (b.exchangeMode === 1) return !cdkLimited;
    if (!cdkLimited) return true;
    if (s === null || e === null) return false;
    if (!b.exchangeStart || !b.exchangeEnd) return false;
    return new Date(b.exchangeStart).getTime() >= s && new Date(b.exchangeEnd).getTime() <= e;
  });
});
const validateSelectedBag = () => {
  if (form.giftBagId > 0 && !filteredBags.value.some((b: GiftBagRecord) => b.id === form.giftBagId)) {
    form.giftBagId = 0;
    Message.warning(t('cdk.bag.range.invalid'));
  }
};
const rules = {
  batchName: [{ required: true, message: t('cdk.name.required') }],
  count: [{ required: true, message: t('cdk.count.required') }],
  maxExchange: [{ required: true, message: t('cdk.maxExchange.required') }],
};
const fmt = (d: any) => d ? dayjs(d).format('YYYY-MM-DD HH:mm:ss') : '';
const onStartChange = (d: any) => { form.exchangeStart = fmt(d); validateSelectedBag(); };
const onEndChange = (d: any) => { form.exchangeEnd = fmt(d); validateSelectedBag(); };
const formToJson = () => {
  form.rewardJson = JSON.stringify({
    nx: reward.nx || 0, maple: reward.maple || 0, meso: reward.meso || 0,
    items: reward.items.filter(i => i.id > 0).map(i => ({ id: i.id, qty: i.qty || 0, period: i.period || 0 })),
  });
};
const jsonToForm = () => {
  try {
    const o = JSON.parse(form.rewardJson || '{}');
    reward.nx = o.nx || 0; reward.maple = o.maple || 0; reward.meso = o.meso || 0;
    reward.items = Array.isArray(o.items) ? o.items.map((i: any) => ({ id: i.id || 0, qty: i.qty || 0, period: i.period || 0 })) : [];
  } catch (e) { /* 保留原值 */ }
};
const load = async () => { loading.value = true; try { const { data } = await listCdkBatches(); rows.value = data; } finally { loading.value = false; } };
const openCreate = () => {
  Object.assign(form, { batchName: '', rechargeAmount: 0, giftBagId: 0, count: 1, maxExchange: 1,
    exchangeStart: '', exchangeEnd: '', remark: '', rewardJson: '{"nx":0,"maple":0,"meso":0,"items":[]}' });
  Object.assign(reward, { nx: 0, maple: 0, meso: 0, items: [] });
  startDate.value = null; endDate.value = null; formToJson(); dialog.value = true;
};
const submit = async () => {
  const validError = await formRef.value?.validate();
  if (validError) return;
  try { formToJson(); JSON.parse(form.rewardJson || '{}'); } catch (e) { Message.error(t('giftbag.json.invalid')); return; }
  if (form.exchangeStart && form.exchangeEnd && form.exchangeStart >= form.exchangeEnd) {
    Message.error(t('giftbag.time.order')); return;
  }
  try { await createCdkBatch(form); Message.success(t('message.success')); dialog.value = false; load(); }
  catch (e: any) { Message.error(e?.message || 'error'); }
};
const showCodes = async (id: number) => { const { data } = await listCdkCodes(id); codes.value = data; codeDialog.value = true; };
const loadBags = async () => { const { data } = await listGiftBags(); bags.value = data; };
const doDeleteBatch = async (id: number) => {
  try { await deleteCdkBatch(id); Message.success(t('message.success')); load(); }
  catch (e: any) { Message.error(e?.response?.data?.message || e?.message || 'error'); }
};
onMounted(() => { load(); loadBags(); });
</script>
<script lang="ts">export default { name: 'CdkAdmin' };</script>
<style lang="less" scoped>
.help { color: var(--color-text-3); font-size: 12px; }
</style>
