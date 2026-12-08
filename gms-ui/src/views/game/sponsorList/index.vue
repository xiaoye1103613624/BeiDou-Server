<template>
  <div class="container">
    <Breadcrumb />
    <a-card class="general-card" :title="$t('sponsorList.title')">
      <a-table row-key="accountId" :loading="loading" :data="accounts" :pagination="{ pageSize: 20 }" :bordered="{ cell: true }">
        <template #columns>
          <a-table-column title="accountId" data-index="accountId" :width="90" />
          <a-table-column :title="$t('sponsorList.account')" data-index="accountName" />
          <a-table-column :title="$t('sponsorList.total')" data-index="total" />
          <a-table-column :title="$t('sponsorList.chars')">
            <template #cell="{ record }">
              <a-space wrap>
                <a-tag v-for="c in record.characters" :key="c.characterId" @click="pickChar(record.accountId, c.characterId)">
                  {{ c.characterName }}({{ c.characterId }}) : {{ c.total }}
                </a-tag>
              </a-space>
            </template>
          </a-table-column>
          <a-table-column :title="$t('sponsorList.operate')">
            <template #cell="{ record }"><a-button size="mini" @click="pickAccount(record.accountId)">{{ $t('sponsorList.view') }}</a-button></template>
          </a-table-column>
        </template>
      </a-table>
    </a-card>
    <a-card v-if="curAccount" class="general-card" style="margin-top:12px" :title="$t('sponsorList.detail')">
      <a-space style="margin-bottom:12px">
        <a-select v-model="period" style="width:140px" @change="loadSummary">
          <a-option value="day">{{ $t('sponsorList.day') }}</a-option>
          <a-option value="week">{{ $t('sponsorList.week') }}</a-option>
          <a-option value="month">{{ $t('sponsorList.month') }}</a-option>
          <a-option value="quarter">{{ $t('sponsorList.quarter') }}</a-option>
          <a-option value="year">{{ $t('sponsorList.year') }}</a-option>
          <a-option value="all">{{ $t('sponsorList.all') }}</a-option>
        </a-select>
        <a-tag>{{ $t('sponsorList.periodTotal') }}: {{ summary.total }} / {{ summary.count }}</a-tag>
        <a-button size="mini" @click="loadAudit">{{ $t('sponsorList.cdkLog') }}</a-button>
      </a-space>
      <a-tabs>
        <a-tab-pane key="ledger" :title="$t('sponsorList.ledger')">
          <a-table row-key="id" :data="summary.rows" :pagination="{ pageSize: 20 }" :bordered="{ cell: true }">
            <template #columns>
              <a-table-column title="accountId" data-index="accountId" :width="90" />
              <a-table-column title="characterId" data-index="characterId" :width="90" />
              <a-table-column :title="$t('sponsorList.char')" data-index="characterName" />
              <a-table-column :title="$t('sponsorList.amount')" data-index="amount" />
              <a-table-column :title="$t('sponsorList.source')" data-index="source" />
              <a-table-column :title="$t('sponsorList.time')" data-index="createTime" />
            </template>
          </a-table>
        </a-tab-pane>
        <a-tab-pane key="audit" :title="$t('sponsorList.audit')">
          <a-table row-key="id" :data="audits" :pagination="{ pageSize: 20 }" :bordered="{ cell: true }">
            <template #columns>
              <a-table-column title="accountId" data-index="accountId" :width="90" />
              <a-table-column title="characterId" data-index="characterId" :width="90" />
              <a-table-column :title="$t('sponsorList.action')" data-index="action" />
              <a-table-column :title="$t('sponsorList.amount')" data-index="amount" />
              <a-table-column :title="$t('sponsorList.detail')" data-index="detail" />
              <a-table-column :title="$t('sponsorList.time')" data-index="createTime" />
            </template>
          </a-table>
        </a-tab-pane>
      </a-tabs>
    </a-card>
  </div>
</template>
<script setup lang="ts">
import { ref, onMounted } from 'vue';
import { useI18n } from 'vue-i18n';
import Breadcrumb from '@/components/breadcrumb/index.vue';
import { getSponsorAudit, getSponsorSummary, listSponsorAccounts, AccountSummary } from '@/api/sponsorAdmin';
const { t } = useI18n();
const loading = ref(false);
const accounts = ref<AccountSummary[]>([]);
const curAccount = ref<number | null>(null);
const curChar = ref<number | null>(null);
const period = ref('month');
const summary = ref<{ total: number; count: number; rows: Record<string, unknown>[] }>({ total: 0, count: 0, rows: [] });
const audits = ref<Record<string, unknown>[]>([]);
const load = async () => { loading.value = true; try { const { data } = await listSponsorAccounts();
  accounts.value = data; } finally { loading.value = false; } };
const loadSummary = async () => {
  if (!curAccount.value) return;
  const { data } = await getSponsorSummary(curAccount.value, curChar.value, period.value);
  summary.value = data;
};
const loadAudit = async () => {
  const { data } = await getSponsorAudit(curChar.value ? { characterId: curChar.value } : { accountId: curAccount.value! });
  audits.value = data;
};
const pickAccount = async (id: number) => { curAccount.value = id; curChar.value = null; await loadSummary(); await loadAudit(); };
const pickChar = async (accountId: number, characterId: number) => { curAccount.value = accountId; curChar.value = characterId; await loadSummary(); await loadAudit(); };
onMounted(load);
</script>
<script lang="ts">export default { name: 'SponsorList' };</script>
<style lang="less" scoped></style>
