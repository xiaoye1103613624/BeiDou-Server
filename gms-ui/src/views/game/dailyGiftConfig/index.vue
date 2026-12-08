<template>
  <div class="container">
    <Breadcrumb />
    <a-card class="general-card" :title="$t('menu.game.dailyGiftConfig')">
      <!-- 状态条 + reload -->
      <div class="status-bar">
        <a-space wrap :size="12">
          <a-tag color="blue">{{ $t('dailyGift.status.days') }}: {{ reloadState?.dayCount ?? '-' }}</a-tag>
          <a-tag :color="reloadState?.dbBacked ? 'green' : 'orange'">
            {{ $t('dailyGift.status.source') }}:
            {{ reloadState?.dbBacked ? $t('dailyGift.status.db') : $t('dailyGift.status.fallback') }}
          </a-tag>
          <a-tag :color="reloadState?.loaded ? 'green' : 'red'">
            {{ $t('dailyGift.status.loaded') }}: {{ reloadState?.loaded ? $t('dailyGift.status.yes') : $t('dailyGift.status.no') }}
          </a-tag>
        </a-space>
        <a-space>
          <a-button type="primary" :loading="saving" @click="saveClick">{{ $t('dailyGift.button.save') }}</a-button>
          <a-button type="primary" status="warning" :loading="reloading" @click="reloadClick">
            {{ $t('dailyGift.button.reload') }}
          </a-button>
        </a-space>
      </div>

      <div class="toolbar">
        <span class="hint">{{ $t('dailyGift.hint') }}</span>
      </div>

      <a-table :columns="columns" :data="rows" :loading="loading"
        row-key="day" :pagination="{ pageSize: 28 }" size="small" :scroll="{ y: 560 }">
        <template #itemId="{ record }">
          <a-input-number v-model="record.itemId" :min="0" size="small" />
        </template>
        <template #itemName="{ record }">
          <span>{{ record.itemName || '-' }}</span>
        </template>
        <template #count="{ record }">
          <a-input-number v-model="record.count" :min="0" size="small" />
        </template>
        <template #mesos="{ record }">
          <a-input-number v-model="record.mesos" :min="0" size="small" />
        </template>
        <template #remark="{ record }">
          <a-input v-model="record.remark" size="small" />
        </template>
      </a-table>
    </a-card>
  </div>
</template>

<script setup lang="ts">
import { onMounted, ref } from 'vue';
import { Message } from '@arco-design/web-vue';
import { useI18n } from 'vue-i18n';
import Breadcrumb from '@/components/breadcrumb/index.vue';
import {
  listDailyGiftRewards, saveDailyGiftRewardsBatch, reloadDailyGiftConfig,
  type DailyGiftRewardRecord, type DailyGiftReloadState,
} from '@/api/dailyGiftConfig';

const { t } = useI18n();
const rows = ref<DailyGiftRewardRecord[]>([]);
const reloadState = ref<DailyGiftReloadState | null>(null);
const loading = ref(false);
const saving = ref(false);
const reloading = ref(false);

const columns = [
  { title: t('dailyGift.column.day'), dataIndex: 'day', width: 70 },
  { title: t('dailyGift.column.itemId'), dataIndex: 'itemId', slotName: 'itemId', width: 150 },
  { title: t('dailyGift.column.itemName'), dataIndex: 'itemName', slotName: 'itemName', width: 180 },
  { title: t('dailyGift.column.count'), dataIndex: 'count', slotName: 'count', width: 140 },
  { title: t('dailyGift.column.mesos'), dataIndex: 'mesos', slotName: 'mesos', width: 150 },
  { title: t('dailyGift.column.remark'), dataIndex: 'remark', slotName: 'remark', width: 200 },
];

const load = async () => {
  loading.value = true;
  try {
    const { data } = await listDailyGiftRewards();
    const map = new Map<number, DailyGiftRewardRecord>((data ?? []).map((r) => [r.day, r]));
    const full: DailyGiftRewardRecord[] = [];
    for (let d = 1; d <= 28; d += 1) {
      full.push(map.get(d) ?? { day: d, itemId: 0, count: 0, mesos: 0, remark: '' });
    }
    rows.value = full;
  } finally { loading.value = false; }
};

const loadState = async () => {
  const { data } = await reloadDailyGiftConfig();
  reloadState.value = data;
};

const saveClick = async () => {
  saving.value = true;
  try {
    await saveDailyGiftRewardsBatch(rows.value.map((r) => ({ ...r })));
    Message.success(t('dailyGift.message.saveSuccess'));
    await load(); await loadState();
  } finally { saving.value = false; }
};

const reloadClick = async () => {
  reloading.value = true;
  try {
    const { data } = await reloadDailyGiftConfig();
    reloadState.value = data;
    Message.success(`${t('dailyGift.message.reloadSuccess')} (${t('dailyGift.status.days')}=${data.dayCount})`);
  } finally { reloading.value = false; }
};

onMounted(() => { load(); loadState(); });
</script>

<style scoped>
.status-bar { display: flex; justify-content: space-between; align-items: center; margin-bottom: 16px; }
.toolbar { margin-bottom: 12px; }
.hint { color: var(--color-text-3); font-size: 12px; }
</style>
