<template>
  <div class="container">
    <Breadcrumb />
    <a-card class="general-card" :title="$t('menu.game.witchForest')">
      <!-- 状态条 + reload -->
      <div class="status-bar">
        <a-space wrap :size="12">
          <a-tag color="arcoblue">{{ $t('witchForest.status.rewards') }}: {{ reloadState?.activeRewards ?? '-' }}</a-tag>
          <a-tag :color="reloadState?.hasConfig ? 'green' : 'red'">
            {{ $t('witchForest.status.config') }}: {{ reloadState?.hasConfig ? $t('witchForest.status.loaded') : $t('witchForest.status.absent') }}
          </a-tag>
          <a-tag color="orange">{{ $t('witchForest.status.cycle') }}: {{ reloadState?.cycleMinutes ?? '-' }} {{ $t('witchForest.unit.min') }}</a-tag>
        </a-space>
        <a-button type="primary" status="warning" :loading="reloading" @click="reloadClick">
          {{ $t('witchForest.button.reload') }}
        </a-button>
      </div>

      <a-tabs lazy-load type="card-gutter" :default-active-key="'reward'">
        <!-- 奖项 -->
        <a-tab-pane key="reward" :title="$t('witchForest.tab.reward')">
          <div class="toolbar">
            <a-space>
              <a-select v-model="rewardPoolFilter" :style="{ width: '160px' }" allow-clear
                :placeholder="$t('witchForest.filter.pool')">
                <a-option :value="0">{{ $t('witchForest.pool.normal') }}</a-option>
                <a-option :value="1">{{ $t('witchForest.pool.advanced') }}</a-option>
              </a-select>
              <a-button type="primary" @click="openRewardAdd">{{ $t('witchForest.button.add') }}</a-button>
            </a-space>
          </div>
          <a-table :columns="rewardColumns" :data="filteredRewards" :loading="rewardLoading"
            row-key="id" :pagination="{ pageSize: 20 }" size="small">
            <template #operation="{ record }">
              <a-space>
                <a-link @click="openRewardEdit(record)">{{ $t('witchForest.button.edit') }}</a-link>
                <a-popconfirm :content="$t('witchForest.confirm.delete')" @confirm="deleteRewardClick(record.id!)">
                  <a-link status="danger">{{ $t('witchForest.button.delete') }}</a-link>
                </a-popconfirm>
              </a-space>
            </template>
          </a-table>
        </a-tab-pane>

        <!-- 全局活动配置 -->
        <a-tab-pane key="config" :title="$t('witchForest.tab.config')">
          <a-form :model="configForm" layout="vertical" style="max-width: 560px">
            <a-form-item :label="$t('witchForest.config.cost50')">
              <a-input-number v-model="configForm.cost50" :min="0" />
            </a-form-item>
            <a-form-item :label="$t('witchForest.config.cost100')">
              <a-input-number v-model="configForm.cost100" :min="0" />
            </a-form-item>
            <a-form-item :label="$t('witchForest.config.tenDrawCount')">
              <a-input-number v-model="configForm.tenDrawCount" :min="1" />
            </a-form-item>
            <a-form-item :label="$t('witchForest.config.miracleWindow')">
              <a-space>
                <a-time-picker v-model="configForm.miracleFrom" format="HH:mm:ss" />
                <span>~</span>
                <a-time-picker v-model="configForm.miracleTo" format="HH:mm:ss" />
              </a-space>
            </a-form-item>
            <a-form-item :label="$t('witchForest.config.cycleMinutes')">
              <a-input-number v-model="configForm.cycleMinutes" :min="1" />
            </a-form-item>
            <a-form-item :label="$t('witchForest.config.endAt')">
              <a-date-picker v-model="configForm.endAt" show-time format="YYYY-MM-DD HH:mm:ss" allow-clear />
            </a-form-item>
            <a-form-item :label="$t('witchForest.config.enabled')">
              <a-switch v-model="configForm.enabled" :checked-value="1" :unchecked-value="0" />
            </a-form-item>
            <a-space>
              <a-button type="primary" :loading="configSaving" @click="saveConfigClick">
                {{ $t('witchForest.button.save') }}
              </a-button>
              <a-button v-if="configForm.id" status="danger" @click="deleteConfigClick">
                {{ $t('witchForest.button.delete') }}
              </a-button>
            </a-space>
          </a-form>
        </a-tab-pane>
      </a-tabs>

      <!-- 奖项编辑 -->
      <a-modal v-model:visible="rewardModal" :title="rewardEditing ? $t('witchForest.button.edit') : $t('witchForest.button.add')"
        :on-before-ok="saveRewardClick">
        <a-form :model="rewardForm" layout="vertical">
          <a-form-item :label="$t('witchForest.reward.pool')">
            <a-select v-model="rewardForm.poolType">
              <a-option :value="0">{{ $t('witchForest.pool.normal') }}</a-option>
              <a-option :value="1">{{ $t('witchForest.pool.advanced') }}</a-option>
            </a-select>
          </a-form-item>
          <a-form-item label="itemId"><a-input-number v-model="rewardForm.itemId" :min="1" /></a-form-item>
          <a-form-item :label="$t('witchForest.reward.qty')"><a-input-number v-model="rewardForm.qty" :min="1" /></a-form-item>
          <a-form-item :label="$t('witchForest.reward.weight')"><a-input-number v-model="rewardForm.weight" :min="0" /></a-form-item>
          <a-form-item :label="$t('witchForest.reward.grade')">
            <a-select v-model="rewardForm.grade">
              <a-option v-for="g in [0,1,2,3,4]" :key="g" :value="g">{{ g }}</a-option>
            </a-select>
          </a-form-item>
          <a-form-item :label="$t('witchForest.reward.window')">
            <a-space>
              <a-time-picker v-model="rewardForm.effectiveFrom" format="HH:mm:ss" allow-clear />
              <span>~</span>
              <a-time-picker v-model="rewardForm.effectiveTo" format="HH:mm:ss" allow-clear />
            </a-space>
          </a-form-item>
          <a-form-item :label="$t('witchForest.reward.enabled')">
            <a-switch v-model="rewardForm.enabled" :checked-value="1" :unchecked-value="0" />
          </a-form-item>
        </a-form>
      </a-modal>
    </a-card>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, ref } from 'vue';
import { Message } from '@arco-design/web-vue';
import { useI18n } from 'vue-i18n';
import Breadcrumb from '@/components/breadcrumb/index.vue';
import {
  listWitchRewards, saveWitchReward, deleteWitchReward,
  getWitchConfig, saveWitchConfig, deleteWitchConfig, reloadWitchConfig,
  type WitchRewardRecord, type WitchActivityConfigRecord, type WitchReloadState,
} from '@/api/witchConfig';

const { t } = useI18n();
const rewards = ref<WitchRewardRecord[]>([]);
const reloadState = ref<WitchReloadState | null>(null);
const rewardLoading = ref(false);
const reloading = ref(false);
const rewardPoolFilter = ref<number | undefined>(undefined);
const filteredRewards = computed(() =>
  rewardPoolFilter.value === undefined ? rewards.value : rewards.value.filter(r => r.poolType === rewardPoolFilter.value));

const rewardColumns = [
  { title: 'pool', dataIndex: 'poolType' },
  { title: 'itemId', dataIndex: 'itemId' },
  { title: t('witchForest.reward.qty'), dataIndex: 'qty' },
  { title: t('witchForest.reward.weight'), dataIndex: 'weight' },
  { title: t('witchForest.reward.grade'), dataIndex: 'grade' },
  { title: t('witchForest.reward.window'), key: 'window' },
  { title: t('witchForest.column.operation'), slotName: 'operation' },
];

const loadRewards = async () => {
  rewardLoading.value = true;
  try { const { data } = await listWitchRewards(); rewards.value = data ?? []; }
  finally { rewardLoading.value = false; }
};
const loadConfig = async () => {
  const { data } = await getWitchConfig();
  if (data) configForm.value = {
    ...data,
    miracleFrom: data.miracleFrom || undefined,
    miracleTo: data.miracleTo || undefined,
    endAt: data.endAt || undefined,
  } as WitchActivityConfigRecord;
};
const loadState = async () => {
  const { data } = await reloadWitchConfig(); reloadState.value = data;
};
const reloadClick = async () => {
  reloading.value = true;
  try {
    const { data } = await reloadWitchConfig();
    reloadState.value = data;
    Message.success(`${t('witchForest.message.reloadSuccess')} (${t('witchForest.status.rewards')}=${data.activeRewards})`);
  } finally { reloading.value = false; }
};

const rewardModal = ref(false);
const rewardEditing = ref(false);
const emptyReward = (): WitchRewardRecord => ({
  poolType: 0, itemId: 2000000, qty: 1, weight: 100, grade: 0,
  effectiveFrom: undefined, effectiveTo: undefined, enabled: 1, sortOrder: 0,
});
const rewardForm = ref<WitchRewardRecord>(emptyReward());
const openRewardAdd = () => { rewardForm.value = emptyReward(); rewardEditing.value = false; rewardModal.value = true; };
const openRewardEdit = (r: WitchRewardRecord) => {
  rewardForm.value = { ...r, effectiveFrom: r.effectiveFrom || undefined, effectiveTo: r.effectiveTo || undefined };
  rewardEditing.value = true; rewardModal.value = true;
};
const saveRewardClick = async () => {
  await saveWitchReward(rewardForm.value);
  Message.success(t('witchForest.message.saveSuccess'));
  await loadRewards(); await loadState();
  return true;
};
const deleteRewardClick = async (id: number) => {
  await deleteWitchReward(id); Message.success(t('witchForest.message.deleteSuccess')); await loadRewards(); await loadState();
};

const configForm = ref<WitchActivityConfigRecord>({
  cost50: 50, cost100: 100, tenDrawCount: 10,
  miracleFrom: undefined, miracleTo: undefined, cycleMinutes: 5, endAt: undefined, enabled: 1,
});
const configSaving = ref(false);
const saveConfigClick = async () => {
  configSaving.value = true;
  try { await saveWitchConfig(configForm.value); Message.success(t('witchForest.message.saveSuccess')); await loadConfig(); await loadState(); }
  finally { configSaving.value = false; }
};
const deleteConfigClick = async () => {
  if (configForm.value.id) { await deleteWitchConfig(configForm.value.id); Message.success(t('witchForest.message.deleteSuccess')); await loadState(); }
};

onMounted(() => { loadRewards(); loadConfig(); loadState(); });
</script>

<style scoped>
.status-bar { display: flex; justify-content: space-between; align-items: center; margin-bottom: 16px; }
.toolbar { margin-bottom: 12px; }
</style>
