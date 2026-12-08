<template>
  <div class="container">
    <Breadcrumb />
    <a-card class="general-card" :title="$t('menu.game.breakthroughStone')">
      <!-- 状态条 + reload -->
      <div class="status-bar">
        <a-space wrap :size="12">
          <a-tag color="green">{{ $t('breakthrough.status.tiers') }}: {{ reloadState?.activeTiers ?? '-' }}</a-tag>
          <a-tag :color="reloadState?.hasConfig ? 'green' : 'red'">
            {{ $t('breakthrough.status.config') }}: {{ reloadState?.hasConfig ? $t('breakthrough.status.loaded') : $t('breakthrough.status.absent') }}
          </a-tag>
          <a-tag color="orange">{{ $t('breakthrough.status.cycle') }}: {{ reloadState?.cycleMinutes ?? '-' }} {{ $t('breakthrough.unit.min') }}</a-tag>
        </a-space>
        <a-button type="primary" status="warning" :loading="reloading" @click="reloadClick">
          {{ $t('breakthrough.button.reload') }}
        </a-button>
      </div>

      <div class="toolbar">
        <a-space>
          <a-button type="primary" @click="openTierAdd">{{ $t('breakthrough.button.add') }}</a-button>
          <span class="hint">{{ $t('breakthrough.hint') }}</span>
        </a-space>
      </div>
      <a-table :columns="tierColumns" :data="tiers" :loading="tierLoading"
        row-key="id" :pagination="{ pageSize: 20 }" size="small">
        <template #itemName="{ record }">
          <span>{{ record.itemName || '-' }}</span>
        </template>
        <template #operation="{ record }">
          <a-space>
            <a-link @click="openTierEdit(record)">{{ $t('breakthrough.button.edit') }}</a-link>
            <a-popconfirm :content="$t('breakthrough.confirm.delete')" @confirm="deleteTierClick(record.id!)">
              <a-link status="danger">{{ $t('breakthrough.button.delete') }}</a-link>
            </a-popconfirm>
          </a-space>
        </template>
      </a-table>

      <!-- 档位编辑 -->
      <a-modal v-model:visible="tierModal" :title="tierEditing ? $t('breakthrough.button.edit') : $t('breakthrough.button.add')"
        :on-before-ok="saveTierClick">
        <a-form :model="tierForm" layout="vertical">
          <a-form-item label="itemId"><a-input-number v-model="tierForm.itemId" :min="1" /></a-form-item>
          <a-form-item :label="$t('breakthrough.tier.successRate')">
            <a-input-number v-model="tierForm.successRate" :min="0" :max="100" />
          </a-form-item>
          <a-form-item :label="$t('breakthrough.tier.delta')">
            <a-input-number v-model="tierForm.delta" :min="0" />
          </a-form-item>
          <a-form-item :label="$t('breakthrough.tier.window')">
            <a-space>
              <a-time-picker v-model="tierForm.effectiveFrom" format="HH:mm:ss" allow-clear />
              <span>~</span>
              <a-time-picker v-model="tierForm.effectiveTo" format="HH:mm:ss" allow-clear />
            </a-space>
          </a-form-item>
          <a-form-item :label="$t('breakthrough.tier.enabled')">
            <a-switch v-model="tierForm.enabled" :checked-value="1" :unchecked-value="0" />
          </a-form-item>
        </a-form>
      </a-modal>
    </a-card>
  </div>
</template>

<script setup lang="ts">
import { onMounted, ref } from 'vue';
import { Message } from '@arco-design/web-vue';
import { useI18n } from 'vue-i18n';
import Breadcrumb from '@/components/breadcrumb/index.vue';
import {
  listBreakthroughTiers, saveBreakthroughTier, deleteBreakthroughTier, reloadWitchConfig,
  type BreakthroughTierRecord, type WitchReloadState,
} from '@/api/witchConfig';

const { t } = useI18n();
const tiers = ref<BreakthroughTierRecord[]>([]);
const reloadState = ref<WitchReloadState | null>(null);
const tierLoading = ref(false);
const reloading = ref(false);

const tierColumns = [
  { title: t('breakthrough.column.itemId'), dataIndex: 'itemId' },
  { title: t('breakthrough.column.itemName'), dataIndex: 'itemName', slotName: 'itemName' },
  { title: t('breakthrough.tier.successRate'), dataIndex: 'successRate' },
  { title: t('breakthrough.tier.delta'), dataIndex: 'delta' },
  { title: t('breakthrough.tier.window'), key: 'window' },
  { title: t('breakthrough.column.operation'), slotName: 'operation' },
];

const loadTiers = async () => {
  tierLoading.value = true;
  try { const { data } = await listBreakthroughTiers(); tiers.value = data ?? []; }
  finally { tierLoading.value = false; }
};
const loadState = async () => {
  const { data } = await reloadWitchConfig(); reloadState.value = data;
};
const reloadClick = async () => {
  reloading.value = true;
  try {
    const { data } = await reloadWitchConfig();
    reloadState.value = data;
    Message.success(`${t('breakthrough.message.reloadSuccess')} (${t('breakthrough.status.tiers')}=${data.activeTiers})`);
  } finally { reloading.value = false; }
};

const tierModal = ref(false);
const tierEditing = ref(false);
const emptyTier = (): BreakthroughTierRecord => ({
  itemId: 2630800, successRate: 100, delta: 500000,
  effectiveFrom: undefined, effectiveTo: undefined, enabled: 1, sortOrder: 0,
});
const tierForm = ref<BreakthroughTierRecord>(emptyTier());
const openTierAdd = () => { tierForm.value = emptyTier(); tierEditing.value = false; tierModal.value = true; };
const openTierEdit = (r: BreakthroughTierRecord) => {
  tierForm.value = { ...r, effectiveFrom: r.effectiveFrom || undefined, effectiveTo: r.effectiveTo || undefined };
  tierEditing.value = true; tierModal.value = true;
};
const saveTierClick = async () => {
  await saveBreakthroughTier(tierForm.value);
  Message.success(t('breakthrough.message.saveSuccess'));
  await loadTiers(); await loadState();
  return true;
};
const deleteTierClick = async (id: number) => {
  await deleteBreakthroughTier(id); Message.success(t('breakthrough.message.deleteSuccess')); await loadTiers(); await loadState();
};

onMounted(() => { loadTiers(); loadState(); });
</script>

<style scoped>
.status-bar { display: flex; justify-content: space-between; align-items: center; margin-bottom: 16px; }
.toolbar { margin-bottom: 12px; }
.hint { color: var(--color-text-3); font-size: 12px; }
</style>
