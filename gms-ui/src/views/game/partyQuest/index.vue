<template>
  <div class="container">
    <Breadcrumb />
    <a-card class="general-card" :title="$t('menu.game.partyQuest')">
      <a-tabs type="card-gutter" :default-active-key="'types'" @change="onTabChange">
        <!-- 类型配置 -->
        <a-tab-pane key="types" :title="$t('pq.tab.types')">
          <a-table :columns="typeColumns" :data="types" :loading="loading" row-key="type" size="small" :pagination="false">
            <template #name="{ record }">{{ record.type }}（{{ record.nameZh }}）</template>
            <template #map="{ record }">
              <span v-if="record.mapId">{{ record.mapId }}（{{ record.mapName || '-' }}）</span><span v-else class="ch-detail">-</span>
            </template>
            <template #dailyLimit="{ record }">
              <a-space>
                <a-input-number v-model="drafts[record.type].limit" :min="0" :max="99" size="small" style="width: 70px" />
                <a-switch v-model="drafts[record.type].enabled" size="small" />
                <a-button size="small" type="primary" @click="save(record)">{{ $t('exp.btn.save') }}</a-button>
              </a-space>
            </template>
          </a-table>
        </a-tab-pane>

        <!-- 进入/完成审计 -->
        <a-tab-pane key="visits" :title="$t('pq.tab.visits')">
          <a-form :model="filter" layout="inline" style="margin-bottom: 12px">
            <a-form-item :label="$t('pq.filter.type')">
              <a-select v-model="filter.pqType" allow-clear style="width: 150px">
                <a-option v-for="t in types" :key="t.type" :value="t.type">{{ t.type }}（{{ t.nameZh }}）</a-option>
              </a-select>
            </a-form-item>
            <a-form-item :label="$t('exp.filter.cid')"><a-input-number v-model="filter.cid" :min="1" style="width: 110px" allow-clear /></a-form-item>
            <a-form-item :label="$t('exp.filter.name')"><a-input v-model="filter.name" allow-clear style="width: 120px" /></a-form-item>
            <a-form-item :label="$t('pq.filter.event')">
              <a-select v-model="filter.eventType" allow-clear style="width: 130px">
                <a-option v-for="e in EVENTS" :key="e" :value="e">{{ eventLabel(e) }}</a-option>
              </a-select>
            </a-form-item>
            <a-form-item><a-button type="primary" @click="loadVisits">{{ $t('wildBoss.btn.search') }}</a-button></a-form-item>
          </a-form>
          <a-table :columns="visitColumns" :data="visits" :loading="loading" row-key="id" size="small" :pagination="{ pageSize: 20 }">
            <template #eventType="{ record }">{{ eventLabel(record.eventType) }}</template>
            <template #duration="{ record }">{{ record.durationMs ? formatDurationMs(record.durationMs) : '-' }}</template>
            <template #at="{ record }">{{ formatTime(record.eventAt) }}</template>
          </a-table>
        </a-tab-pane>

        <!-- 掉落配置 -->
        <a-tab-pane key="rewards" :title="$t('pq.tab.rewards')">
          <a-space style="margin-bottom: 12px">
            <a-select v-model="rewardFilter" allow-clear placeholder="全部PQ" style="width: 180px" @change="loadRewards">
              <a-option v-for="t in types" :key="t.type" :value="t.type">{{ t.type }}（{{ t.nameZh }}）</a-option>
            </a-select>
            <a-button type="primary" @click="openAdd">{{ $t('pq.btn.addReward') }}</a-button>
          </a-space>
          <a-table :columns="rewardColumns" :data="rewards" :loading="loading" row-key="id" size="small" :pagination="false">
            <template #item="{ record }">{{ record.itemId }}（{{ record.itemName || '-' }}）</template>
            <template #ops="{ record }">
              <a-popconfirm :title="$t('pq.confirm.delete')" @confirm="delReward(record)">
                <a-button size="small" status="danger">{{ $t('pq.btn.delete') }}</a-button>
              </a-popconfirm>
            </template>
          </a-table>
        </a-tab-pane>

        <!-- 运营目标名录 -->
        <a-tab-pane key="targets" :title="$t('pq.tab.targets')">
          <a-table :columns="targetColumns" :data="targets" row-key="name" size="small" :pagination="false">
            <template #level="{ record }">{{ record.level || '-' }}</template>
            <template #status="{ record }">{{ record.status }}</template>
          </a-table>
          <div class="pq-note">{{ $t('pq.target.note') }}</div>
        </a-tab-pane>
      </a-tabs>
    </a-card>

    <a-modal v-model:visible="addVisible" :title="$t('pq.btn.addReward')" @ok="confirmAdd" @cancel="addVisible = false">
      <a-form :model="addForm" layout="vertical">
        <a-form-item :label="$t('pq.filter.type')">
          <a-select v-model="addForm.pqType" style="width: 100%">
            <a-option v-for="t in types" :key="t.type" :value="t.type">{{ t.type }}（{{ t.nameZh }}）</a-option>
          </a-select>
        </a-form-item>
        <a-form-item label="Boss mobId（可空）"><a-input-number v-model="addForm.bossMobId" :min="0" style="width: 100%" /></a-form-item>
        <a-form-item :label="$t('pq.col.item')"><a-input-number v-model="addForm.itemId" :min="1" style="width: 100%" /></a-form-item>
        <a-form-item :label="$t('pq.col.itemName')"><a-input v-model="addForm.itemName" /></a-form-item>
        <a-form-item :label="$t('pq.col.quantity')"><a-input-number v-model="addForm.quantity" :min="1" style="width: 100%" /></a-form-item>
        <a-form-item :label="$t('pq.col.probability')"><a-input-number v-model="addForm.probability" :min="0" :max="100" :precision="3" style="width: 100%" /></a-form-item>
      </a-form>
    </a-modal>
  </div>
</template>

<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue';
import { Message } from '@arco-design/web-vue';
import type { TableColumnData } from '@arco-design/web-vue/es/table/interface';
import { useI18n } from 'vue-i18n';
import Breadcrumb from '@/components/breadcrumb/index.vue';
import {
  getPQTypes, getPQTargetList, setPQConfig, getPQVisits, getPQRewards, savePQReward, deletePQReward,
  type PQTypeVO,
} from '@/api/partyQuest';

const { t } = useI18n();
const $t = (k: string) => t(String(k));
const types = ref<PQTypeVO[]>([]);
const drafts = reactive<Record<string, { limit: number; enabled: boolean }>>({});
const visits = ref<Array<Record<string, any>>>([]);
const rewards = ref<Array<Record<string, any>>>([]);
const targets = ref<Array<Record<string, any>>>([]);
const loading = ref(false);
const rewardFilter = ref<string | undefined>();
const addVisible = ref(false);
const addForm = reactive({ pqType: '', bossMobId: undefined as number | undefined, itemId: 0, itemName: '', quantity: 1, probability: 100 });
const filter = reactive<{ pqType?: string; cid?: number; name?: string; eventType?: string }>({});
const EVENTS = ['ENTER', 'COMPLETE', 'EXIT', 'FAIL'];
const EVENT_ZH: Record<string, string> = { ENTER: '进入', COMPLETE: '完成', EXIT: '退出', FAIL: '失败' };
function eventLabel(e: string) { return EVENT_ZH[e] ? `${e}（${EVENT_ZH[e]}）` : e; }

function formatDurationMs(ms: number) {
  ms = Math.max(0, Math.floor(ms || 0));
  const h = Math.floor(ms / 3600000); const m = Math.floor((ms % 3600000) / 60000);
  const s = Math.floor((ms % 60000) / 1000); const milli = ms % 1000;
  return `${String(h).padStart(2, '0')}:${String(m).padStart(2, '0')}:${String(s).padStart(2, '0')}.${String(milli).padStart(3, '0')}`;
}
function formatTime(v: string) {
  if (!v) return '-';
  const d = new Date(v); if (isNaN(d.getTime())) return v;
  const p = (n: number, len = 2) => String(n).padStart(len, '0');
  return `${d.getFullYear()}-${p(d.getMonth() + 1)}-${p(d.getDate())} ${p(d.getHours())}:${p(d.getMinutes())}:${p(d.getSeconds())}.${p(d.getMilliseconds(), 3)}`;
}

const typeColumns: TableColumnData[] = [
  { title: $t('pq.col.type'), slotName: 'name', width: 200 },
  { title: $t('pq.col.map'), slotName: 'map', width: 200 },
  { title: $t('pq.col.boss'), dataIndex: 'hasBoss', width: 90, render: ({ record }: { record: any }) => record.hasBoss ? '有' : '无' },
  { title: $t('pq.col.dailyLimit'), slotName: 'dailyLimit', width: 230 },
];
const visitColumns: TableColumnData[] = [
  { title: $t('pq.col.type'), dataIndex: 'pqType', width: 120 },
  { title: $t('exp.col.cid'), dataIndex: 'characterId', width: 100 },
  { title: $t('exp.col.name'), dataIndex: 'characterName', width: 120 },
  { title: $t('pq.filter.event'), slotName: 'eventType', width: 150 },
  { title: $t('exp.col.duration'), slotName: 'duration', width: 130 },
  { title: $t('exp.col.detail'), dataIndex: 'detail', width: 200 },
  { title: $t('exp.col.at'), slotName: 'at', width: 210 },
];
const targetColumns: TableColumnData[] = [
  { title: $t('pq.col.level'), slotName: 'level', width: 90 },
  { title: $t('pq.col.name'), dataIndex: 'name', width: 200 },
  { title: $t('pq.col.size'), dataIndex: 'size', width: 120 },
  { title: $t('pq.col.note'), dataIndex: 'note', width: 260 },
  { title: $t('pq.col.status'), slotName: 'status', width: 260 },
];
const rewardColumns: TableColumnData[] = [
  { title: $t('pq.col.type'), dataIndex: 'pqType', width: 120 },
  { title: $t('pq.col.bossMob'), dataIndex: 'bossMobId', width: 110 },
  { title: $t('pq.col.item'), slotName: 'item', width: 200 },
  { title: $t('pq.col.quantity'), dataIndex: 'quantity', width: 90 },
  { title: $t('pq.col.probability'), dataIndex: 'probability', width: 110 },
  { title: '操作', slotName: 'ops', width: 100 },
];

async function loadTypes() {
  try {
    const res = await getPQTypes(); types.value = res.data || [];
    types.value.forEach((x) => { drafts[x.type] = { limit: x.dailyLimit, enabled: x.enabled }; });
  } catch (e) { Message.error($t('exp.msg.fail')); }
}
async function save(rec: PQTypeVO) {
  try {
    await setPQConfig({ pqType: rec.type, dailyLimit: drafts[rec.type].limit, enabled: drafts[rec.type].enabled });
    Message.success($t('exp.msg.ok')); await loadTypes();
  } catch (e) { Message.error($t('exp.msg.fail')); }
}
async function loadVisits() {
  loading.value = true;
  try {
    const res = await getPQVisits({ pqType: filter.pqType || undefined, cid: filter.cid || undefined, name: filter.name || undefined, eventType: filter.eventType || undefined, offset: 0, limit: 100 });
    visits.value = res.data || [];
  } catch (e) { Message.error($t('exp.msg.fail')); }
  finally { loading.value = false; }
}
async function loadRewards() {
  try { const res = await getPQRewards(rewardFilter.value || undefined); rewards.value = res.data || []; }
  catch (e) { Message.error($t('exp.msg.fail')); }
}
function openAdd() { addVisible.value = true; }
async function confirmAdd() {
  try {
    await savePQReward({ ...addForm, bossMobId: addForm.bossMobId || undefined });
    Message.success($t('exp.msg.ok')); addVisible.value = false; await loadRewards();
  } catch (e) { Message.error($t('exp.msg.fail')); }
}
async function delReward(rec: Record<string, any>) {
  try { await deletePQReward({ id: rec.id }); Message.success($t('exp.msg.ok')); await loadRewards(); }
  catch (e) { Message.error($t('exp.msg.fail')); }
}
async function loadTargets() {
  try { const res = await getPQTargetList(); targets.value = res.data || []; }
  catch (e) { Message.error($t('exp.msg.fail')); }
}
function onTabChange(k: string | number) {
  const key = String(k);
  if (key === 'visits') loadVisits();
  else if (key === 'rewards') loadRewards();
  else if (key === 'targets') loadTargets();
}
onMounted(() => loadTypes());
</script>

<script lang="ts">
export default { name: 'PartyQuest' };
</script>

<style scoped>
.container { padding: 0; }
.general-card { min-height: 600px; }
.ch-detail { color: var(--color-text-3); }
.pq-note { margin-top: 12px; color: var(--color-text-3); font-size: 12px; }
</style>
