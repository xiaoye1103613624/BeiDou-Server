<template>
  <div class="container">
    <Breadcrumb />
    <a-card class="general-card" :title="$t('cdk.title')">
      <a-alert style="margin-bottom:12px" type="info">{{ $t('cdk.tip') }}</a-alert>
      <a-space style="margin-bottom:12px">
        <a-button type="primary" @click="dialog=true">{{ $t('cdk.create') }}</a-button>
        <a-button @click="load">{{ $t('button.search') }}</a-button>
      </a-space>
      <a-table row-key="id" :loading="loading" :data="rows" :pagination="{ pageSize: 20 }" :bordered="{ cell: true }">
        <template #columns>
          <a-table-column title="ID" data-index="id" :width="70" />
          <a-table-column :title="$t('cdk.name')" data-index="batchName" />
          <a-table-column :title="$t('cdk.amount')" data-index="rechargeAmount" />
          <a-table-column :title="$t('cdk.bag')" data-index="giftBagId" />
          <a-table-column :title="$t('cdk.count')">
            <template #cell="{ record }">{{ record.usedCount }}/{{ record.totalCount }}</template>
          </a-table-column>
          <a-table-column :title="$t('cdk.maxExchange')" data-index="maxExchange" />
          <a-table-column :title="$t('cdk.remark')" data-index="remark" />
          <a-table-column :title="$t('cdk.codes')">
            <template #cell="{ record }"><a-button size="mini" @click="showCodes(record.id)">{{ $t('cdk.viewCodes') }}</a-button></template>
          </a-table-column>
        </template>
      </a-table>
    </a-card>
    <a-modal v-model:visible="dialog" :title="$t('cdk.create')" @ok="submit" @cancel="dialog=false" width="600px">
      <a-form :model="form" layout="vertical">
        <a-form-item :label="$t('cdk.name')" required><a-input v-model="form.batchName" /></a-form-item>
        <a-form-item :label="$t('cdk.amount')"><a-input-number v-model="form.rechargeAmount" :min="0" /></a-form-item>
        <a-form-item :label="$t('cdk.bag')"><a-input-number v-model="form.giftBagId" :min="0" /></a-form-item>
        <a-form-item :label="$t('cdk.count')"><a-input-number v-model="form.count" :min="1" :max="10000" /></a-form-item>
        <a-form-item :label="$t('cdk.maxExchange')"><a-input-number v-model="form.maxExchange" :min="1" /></a-form-item>
        <a-form-item :label="$t('cdk.start')"><a-input placeholder="yyyy-MM-dd HH:mm:ss" v-model="form.exchangeStart" /></a-form-item>
        <a-form-item :label="$t('cdk.end')"><a-input placeholder="yyyy-MM-dd HH:mm:ss" v-model="form.exchangeEnd" /></a-form-item>
        <a-form-item :label="$t('cdk.remark')"><a-input v-model="form.remark" /></a-form-item>
        <a-form-item :label="$t('cdk.reward')"><a-textarea v-model="form.rewardJson" :rows="3" placeholder='{"nx":0,"maple":0,"meso":0,"items":[]}' /></a-form-item>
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
import { ref, reactive, onMounted } from 'vue';
import { Message } from '@arco-design/web-vue';
import { useI18n } from 'vue-i18n';
import Breadcrumb from '@/components/breadcrumb/index.vue';
import { createCdkBatch, listCdkBatches, listCdkCodes, CdkBatchRecord, CdkCodeRecord } from '@/api/sponsorAdmin';
const { t } = useI18n();
const loading = ref(false);
const rows = ref<CdkBatchRecord[]>([]);
const dialog = ref(false);
const codeDialog = ref(false);
const codes = ref<CdkCodeRecord[]>([]);
interface CdkForm { batchName: string; rechargeAmount: number; giftBagId: number; count: number;
  maxExchange: number; exchangeStart: string; exchangeEnd: string; remark: string; rewardJson: string }
const form = reactive<CdkForm>({ batchName: '', rechargeAmount: 0, giftBagId: 0, count: 1,
  maxExchange: 1, exchangeStart: '', exchangeEnd: '', remark: '', rewardJson: '' });
const load = async () => { loading.value = true; try { const { data } = await listCdkBatches();
  rows.value = data; } finally { loading.value = false; } };
const submit = async () => { try { await createCdkBatch(form); Message.success('生成成功'); dialog.value = false; load(); } catch (e: any) { Message.error(e?.message || 'error'); } };
const showCodes = async (id: number) => { const { data } = await listCdkCodes(id);
  codes.value = data; codeDialog.value = true; };
onMounted(load);
</script>
<script lang="ts">export default { name: 'CdkAdmin' };</script>
<style lang="less" scoped></style>
