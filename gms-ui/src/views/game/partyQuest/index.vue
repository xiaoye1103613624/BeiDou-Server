<template>
  <div class="container">
    <Breadcrumb />
    <a-card class="general-card" :title="$t('menu.game.partyQuest')">
      <a-tabs type="card-gutter" :default-active-key="'chains'" @change="onTabChange">
        <!-- 副本链路 -->
        <a-tab-pane key="chains" :title="$t('pq.tab.chains')">
          <div class="pq-note">{{ $t('pq.chain.note') }}</div>
          <a-table :columns="chainColumns" :data="chains" :loading="loading" row-key="chainKey" size="small" :pagination="false">
            <template #name="{ record }">{{ record.chainKey }}（{{ record.nameZh }}）</template>
            <template #stages="{ record }">
              <a-popover position="tl" trigger="hover">
                <a-tag color="arcoblue">{{ record.stageCount }} 张阶段图</a-tag>
                <template #content>
                  <div class="stage-list">{{ record.stageMaps.join(', ') }}</div>
                </template>
              </a-popover>
            </template>
            <template #boss="{ record }">
              <span v-if="record.hasBoss">{{ record.bossMobs.join(', ') }}</span>
              <a-tag v-else color="gray">无Boss(解谜型)</a-tag>
            </template>
            <template #reward="{ record }">
              <span v-if="record.rewardItems.length">{{ record.rewardItems.join(', ') }}</span>
              <span v-else class="ch-detail">{{ record.rewardNpc ? '见NPC脚本(无直接giveItem)' : '-' }}</span>
            </template>
            <template #dailyLimit="{ record }">
              <a-space>
                <a-input-number v-model="drafts[record.chainKey].limit" :min="0" :max="99" size="small" style="width: 70px" />
                <a-switch v-model="drafts[record.chainKey].enabled" size="small" />
                <a-button size="small" type="primary" @click="save(record)">{{ $t('exp.btn.save') }}</a-button>
              </a-space>
            </template>
          </a-table>
        </a-tab-pane>

        <!-- 进入审计 -->
        <a-tab-pane key="visits" :title="$t('pq.tab.visits')">
          <a-form :model="filter" layout="inline" style="margin-bottom: 12px">
            <a-form-item :label="$t('pq.filter.chain')">
              <a-select v-model="filter.chainKey" allow-clear style="width: 180px">
                <a-option v-for="c in chains" :key="c.chainKey" :value="c.chainKey">{{ c.chainKey }}（{{ c.nameZh }}）</a-option>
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

        <!-- 运营目标名录 -->
        <a-tab-pane key="targets" :title="$t('pq.tab.targets')">
          <a-table :columns="targetColumns" :data="targets" row-key="name" size="small" :pagination="false">
            <template #level="{ record }">{{ record.level || '-' }}</template>
          </a-table>
          <div class="pq-note">{{ $t('pq.target.note') }}</div>
        </a-tab-pane>
      </a-tabs>
    </a-card>
  </div>
</template>

<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue';
import { Message } from '@arco-design/web-vue';
import type { TableColumnData } from '@arco-design/web-vue/es/table/interface';
import { useI18n } from 'vue-i18n';
import Breadcrumb from '@/components/breadcrumb/index.vue';
import {
  getPQChains, setPQChainConfig, getPQVisits, getPQTargetList, type PQChainVO,
} from '@/api/partyQuest';

const { t } = useI18n();
const $t = (k: string) => t(String(k));
const chains = ref<PQChainVO[]>([]);
const drafts = reactive<Record<string, { limit: number; enabled: boolean }>>({});
const visits = ref<Array<Record<string, any>>>([]);
const targets = ref<Array<Record<string, any>>>([]);
const loading = ref(false);
const filter = reactive<{ chainKey?: string; cid?: number; name?: string; eventType?: string }>({});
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

const chainColumns: TableColumnData[] = [
  { title: $t('pq.col.chain'), slotName: 'name', width: 200 },
  { title: $t('pq.col.stages'), slotName: 'stages', width: 140 },
  { title: $t('pq.col.entry'), dataIndex: 'entryMap', width: 110 },
  { title: $t('pq.col.boss'), slotName: 'boss', width: 180 },
  { title: $t('pq.col.time'), dataIndex: 'timeLimitMin', width: 90 },
  { title: $t('pq.col.reward'), slotName: 'reward', width: 200 },
  { title: $t('pq.col.dailyLimit'), slotName: 'dailyLimit', width: 230 },
];
const visitColumns: TableColumnData[] = [
  { title: $t('pq.col.chain'), dataIndex: 'chainKey', width: 140 },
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
  { title: $t('pq.col.status'), dataIndex: 'status', width: 260 },
];

async function loadChains() {
  try {
    const res = await getPQChains(); chains.value = res.data || [];
    chains.value.forEach((x) => { drafts[x.chainKey] = { limit: x.dailyLimit, enabled: x.enabled }; });
  } catch (e) { Message.error($t('exp.msg.fail')); }
}
async function save(rec: PQChainVO) {
  try {
    await setPQChainConfig({ chainKey: rec.chainKey, dailyLimit: drafts[rec.chainKey].limit, enabled: drafts[rec.chainKey].enabled });
    Message.success($t('exp.msg.ok')); await loadChains();
  } catch (e) { Message.error($t('exp.msg.fail')); }
}
async function loadVisits() {
  loading.value = true;
  try {
    const res = await getPQVisits({ chainKey: filter.chainKey || undefined, cid: filter.cid || undefined, name: filter.name || undefined, eventType: filter.eventType || undefined, offset: 0, limit: 100 });
    visits.value = res.data || [];
  } catch (e) { Message.error($t('exp.msg.fail')); }
  finally { loading.value = false; }
}
async function loadTargets() {
  try { const res = await getPQTargetList(); targets.value = res.data || []; }
  catch (e) { Message.error($t('exp.msg.fail')); }
}
function onTabChange(k: string | number) {
  const key = String(k);
  if (key === 'visits') loadVisits();
  else if (key === 'targets') loadTargets();
}
onMounted(() => loadChains());
</script>

<script lang="ts">
export default { name: 'PartyQuest' };
</script>

<style scoped>
.container { padding: 0; }
.general-card { min-height: 600px; }
.ch-detail { color: var(--color-text-3); }
.pq-note { margin-bottom: 12px; color: var(--color-text-3); font-size: 12px; }
.stage-list { max-width: 400px; word-break: break-all; font-size: 11px; }
</style>
