<template>
  <div class="container">
    <Breadcrumb />
    <a-card class="general-card" :title="$t('menu.game.dailyCheckinConfig')">
      <!-- 状态条 + reload -->
      <div class="status-bar">
        <a-space wrap :size="12">
          <a-tag color="blue">{{ $t('dailyCheckin.status.days') }}: {{ reloadState?.dayCount ?? '-' }}</a-tag>
          <a-tag :color="reloadState?.dbBacked ? 'green' : 'orange'">
            {{ $t('dailyCheckin.status.source') }}:
            {{ reloadState?.dbBacked ? $t('dailyCheckin.status.db') : $t('dailyCheckin.status.fallback') }}
          </a-tag>
          <a-tag :color="reloadState?.loaded ? 'green' : 'red'">
            {{ $t('dailyCheckin.status.loaded') }}: {{ reloadState?.loaded ? $t('dailyCheckin.status.yes') : $t('dailyCheckin.status.no') }}
          </a-tag>
        </a-space>
        <a-space>
          <a-button type="primary" :loading="saving" @click="saveClick">{{ $t('dailyCheckin.button.save') }}</a-button>
          <a-button type="primary" status="warning" :loading="reloading" @click="reloadClick">
            {{ $t('dailyCheckin.button.reload') }}
          </a-button>
        </a-space>
      </div>

      <div class="toolbar">
        <span class="hint">{{ $t('dailyCheckin.hint') }}</span>
      </div>

      <a-table :columns="columns" :data="rows" :loading="loading"
        row-key="day" :pagination="{ pageSize: 28 }" size="small" :scroll="{ y: 560 }">
        <template #iconItemId="{ record }">
          <a-input-number v-model="record.iconItemId" :min="0" size="small" />
        </template>
        <template #mesos="{ record }">
          <a-input-number v-model="record.mesos" :min="0" size="small" />
        </template>
        <template #grantsJson="{ record }">
          <a-input v-model="record.grantsJson" size="small" :placeholder="'[]'" />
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
  listDailyCheckinRewards, saveDailyCheckinRewardsBatch, reloadDailyCheckinConfig,
  type DailyCheckinRewardRecord, type DailyCheckinReloadState,
} from '@/api/dailyCheckinConfig';

const { t } = useI18n();
const rows = ref<DailyCheckinRewardRecord[]>([]);
const reloadState = ref<DailyCheckinReloadState | null>(null);
const loading = ref(false);
const saving = ref(false);
const reloading = ref(false);

const columns = [
  { title: t('dailyCheckin.column.day'), dataIndex: 'day', width: 70 },
  { title: t('dailyCheckin.column.iconItemId'), dataIndex: 'iconItemId', slotName: 'iconItemId', width: 150 },
  { title: t('dailyCheckin.column.mesos'), dataIndex: 'mesos', slotName: 'mesos', width: 150 },
  { title: t('dailyCheckin.column.grantsJson'), dataIndex: 'grantsJson', slotName: 'grantsJson' },
  { title: t('dailyCheckin.column.remark'), dataIndex: 'remark', slotName: 'remark', width: 180 },
];

const load = async () => {
  loading.value = true;
  try {
    const { data } = await listDailyCheckinRewards();
    // 保证 28 天齐全，缺天补默认空行（DB 未建表时列表可能为空）
    const map = new Map<number, DailyCheckinRewardRecord>((data ?? []).map((r) => [r.day, r]));
    const full: DailyCheckinRewardRecord[] = [];
    for (let d = 1; d <= 28; d += 1) {
      full.push(map.get(d) ?? { day: d, iconItemId: 0, mesos: 0, grantsJson: '[]', remark: '' });
    }
    rows.value = full;
  } finally { loading.value = false; }
};

const loadState = async () => {
  const { data } = await reloadDailyCheckinConfig();
  reloadState.value = data;
};

const saveClick = async () => {
  saving.value = true;
  try {
    await saveDailyCheckinRewardsBatch(rows.value.map((r) => ({ ...r })));
    Message.success(t('dailyCheckin.message.saveSuccess'));
    await load(); await loadState();
  } finally { saving.value = false; }
};

const reloadClick = async () => {
  reloading.value = true;
  try {
    const { data } = await reloadDailyCheckinConfig();
    reloadState.value = data;
    Message.success(`${t('dailyCheckin.message.reloadSuccess')} (${t('dailyCheckin.status.days')}=${data.dayCount})`);
  } finally { reloading.value = false; }
};

onMounted(() => { load(); loadState(); });
</script>

<style scoped>
.status-bar { display: flex; justify-content: space-between; align-items: center; margin-bottom: 16px; }
.toolbar { margin-bottom: 12px; }
.hint { color: var(--color-text-3); font-size: 12px; }
</style>
