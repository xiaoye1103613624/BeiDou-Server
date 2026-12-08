<template>
  <div class="container">
    <Breadcrumb />
    <a-card class="general-card" :title="$t('menu.game.wildBoss')">
      <template #extra>
        <a-space>
          <a-checkbox v-model:checked="autoPoll">{{ $t('wildBoss.poll') }}</a-checkbox>
          <a-button :loading="stateLoading" @click="loadStates">{{ $t('wildBoss.btn.refresh') }}</a-button>
        </a-space>
      </template>

      <a-alert v-if="!managerEnabled" type="warning" show-icon style="margin-bottom: 12px">
        {{ $t('wildBoss.disabledHint') }}
      </a-alert>

      <a-tabs type="card-gutter" :default-active-key="'state'" @change="onTabChange">
        <!-- 实时状态：高密度列表 + 频道状态方块 -->
        <a-tab-pane key="state" :title="$t('wildBoss.tab.state')">
          <div class="matrix-toolbar">
            <a-space wrap :size="12">
              <a-select v-model="selectedWorld" style="width: 120px" @change="onWorldChange">
                <a-option v-for="w in matrix?.worlds || []" :key="w" :value="w">{{ worldLabel(w) }}</a-option>
              </a-select>
              <a-tag color="arcoblue">{{ $t('wildBoss.matrix.rate') }}: {{ matrix?.timeRate ?? 1 }}</a-tag>
              <a-button type="primary" :loading="batchBusy" @click="openGlobalBatch('respawn')">
                {{ $t('wildBoss.btn.batchRespawnDead') }}
              </a-button>
              <a-button status="danger" :loading="batchBusy" @click="openGlobalBatch('disable')">
                {{ $t('wildBoss.btn.batchDisableAlive') }}
              </a-button>
              <span class="matrix-hint">{{ $t('wildBoss.list.hint') }}</span>
            </a-space>
          </div>
          <a-table
            :columns="listColumns"
            :data="matrix?.rows || []"
            :loading="stateLoading"
            :pagination="{ pageSize: 50, showTotal: true }"
            row-key="defKey"
            size="small"
          >
            <template #icon="{ record }">
              <a-tooltip :content="`${record.name} (mob ${record.mobId})`">
                <img class="boss-icon" :src="bossIconUrl(record.mobId)" :alt="record.name"
                     @error="onIconError($event, record.mobId)" />
              </a-tooltip>
            </template>
            <template #boss="{ record }">
              <div class="boss-cell"><b>{{ record.name }}</b><span class="boss-sub">{{ record.category }} · {{ record.defKey }}</span></div>
            </template>
            <template #level="{ record }">
              <a-tag color="purple">Lv.{{ record.level }}</a-tag>
            </template>
            <template #basic="{ record }">
              <div class="basic-cell">
                <span>ID {{ record.mobId }}</span>
                <span>地图 {{ record.mapId }}</span>
                <span>HP {{ formatNum(record.maxHp) }}</span>
              </div>
            </template>
            <template #interval="{ record }">
              <span :title="`基准 ${formatDuration(record.baseIntervalSec)}`">{{ formatDuration(record.effectiveIntervalSec) }}</span>
            </template>
            <template #stat="{ record }">
              <a-space :size="3" wrap>
                <a-tag color="green">存活 {{ aliveCount(record) }}</a-tag>
                <a-tag color="red">死亡 {{ deadCount(record) }}</a-tag>
                <a-tag v-if="disabledCount(record)" color="gray">禁用 {{ disabledCount(record) }}</a-tag>
              </a-space>
            </template>
            <template #channels="{ record }">
              <div class="ch-blocks">
                <a-tooltip v-for="ch in matrix?.channels || []" :key="ch" :content="chTip(record, ch)">
                  <span class="ch-block" :class="chBlockClass(record, ch)" @click="openSpawnDialog(record, ch)">{{ ch }}</span>
                </a-tooltip>
              </div>
            </template>
            <template #lastkill="{ record }">
              <span v-if="latestKill(record)" class="ch-detail">
                {{ formatTime(latestKill(record)!.lastKillAt) }} · {{ latestKill(record)!.lastKillerName || '-' }}
              </span>
              <span v-else class="ch-detail">-</span>
            </template>
            <template #ops="{ record }">
              <a-space :size="4" wrap>
                <a-button type="primary" size="small" @click="openSpawnDialog(record)">{{ $t('wildBoss.btn.spawn') }}</a-button>
                <a-button size="small" @click="openDelayForBoss(record)">{{ $t('wildBoss.btn.delay') }}</a-button>
                <a-button size="small" @click="openIntervalForBoss(record)">{{ $t('wildBoss.btn.setInterval') }}</a-button>
                <a-button size="small" type="text" @click="openDetail(record)">{{ $t('wildBoss.btn.detail') }}</a-button>
              </a-space>
            </template>
          </a-table>
        </a-tab-pane>

        <!-- 击杀记录 -->
        <a-tab-pane key="kill" :title="$t('wildBoss.tab.kill')">
          <a-form :model="killFilter" layout="inline" style="margin-bottom: 12px">
            <a-form-item :label="$t('wildBoss.filter.defKey')">
              <a-select v-model="killFilter.defKey" allow-clear style="width: 160px">
                <a-option v-for="d in defs" :key="d.defKey" :value="d.defKey">{{ d.name }}</a-option>
              </a-select>
            </a-form-item>
            <a-form-item :label="$t('wildBoss.filter.world')">
              <a-select v-model="killFilter.worldId" allow-clear style="width: 130px">
                <a-option v-for="w in matrix?.worlds || []" :key="w" :value="w">{{ worldLabel(w) }}</a-option>
              </a-select>
            </a-form-item>
            <a-form-item :label="$t('wildBoss.filter.channel')">
              <a-input-number v-model="killFilter.channelId" :min="1" style="width: 80px" allow-clear />
            </a-form-item>
            <a-form-item :label="$t('wildBoss.filter.killerId')">
              <a-input-number v-model="killFilter.killerCid" :min="1" style="width: 110px" allow-clear />
            </a-form-item>
            <a-form-item :label="$t('wildBoss.filter.killer')">
              <a-input v-model="killFilter.killerName" allow-clear style="width: 120px" :placeholder="$t('wildBoss.filter.killerHint')" />
            </a-form-item>
            <a-form-item :label="$t('wildBoss.filter.dateRange')">
              <a-range-picker
                v-model="killFilter.range"
                show-time
                format="YYYY-MM-DD HH:mm:ss"
                value-format="YYYY-MM-DD HH:mm:ss"
                style="width: 340px"
              />
            </a-form-item>
            <a-form-item :label="$t('wildBoss.filter.mvp')">
              <a-switch v-model="killFilter.mvp" />
            </a-form-item>
            <a-form-item>
              <a-space>
                <a-button type="primary" @click="loadKills">{{ $t('wildBoss.btn.search') }}</a-button>
                <a-button @click="resetKillFilter">{{ $t('wildBoss.btn.reset') }}</a-button>
              </a-space>
            </a-form-item>
          </a-form>

          <a-table
            :columns="killColumns"
            :data="kills"
            :loading="killLoading"
            :pagination="killPagination"
            row-key="id"
            size="small"
            @page-change="onKillPage"
          >
            <template #boss="{ record }">{{ defName(record.defKey) }}</template>
            <template #killWorld="{ record }">{{ worldLabel(record.worldId) }}</template>
            <template #killer="{ record }">{{ record.killerName || '-' }} (#{{ record.killerCid || '-' }})</template>
            <template #participants="{ record }">
              <a-space wrap :size="4">
                <a-tag v-for="p in record.participants" :key="p.cid" :color="p.mvp ? 'red' : 'arcoblue'">
                  {{ p.name }} · {{ formatNum(p.damage) }}<span v-if="p.mvp"> ★</span>
                </a-tag>
              </a-space>
            </template>
          </a-table>
        </a-tab-pane>

        <!-- 定义 -->
        <a-tab-pane key="def" :title="$t('wildBoss.tab.def')">
          <a-table
            :columns="defColumns"
            :data="defs"
            :pagination="{ pageSize: 50 }"
            row-key="defKey"
            size="small"
          />
        </a-tab-pane>
      </a-tabs>
    </a-card>

    <a-modal v-model:visible="delayVisible" :title="$t('wildBoss.dialog.delay.title')" @ok="confirmDelay" @cancel="delayVisible = false">
      <a-input v-model="delayText" placeholder="00:10:00" style="width: 100%" />
      <span style="margin-left: 8px">{{ $t('wildBoss.hms.hint') }}</span>
    </a-modal>

    <a-modal v-model:visible="intervalVisible" :title="$t('wildBoss.dialog.interval.title')" @ok="confirmInterval" @cancel="intervalVisible = false">
      <a-input v-model="intervalText" placeholder="03:00:00" style="width: 100%" />
      <span style="margin-left: 8px">{{ $t('wildBoss.hms.hint') }}</span>
    </a-modal>

    <!-- 单个 Boss 刷新弹窗：1-20 频道勾选 -->
    <a-modal v-model:visible="spawnDialogVisible" :title="$t('wildBoss.dialog.spawn.title')" @ok="confirmSpawnDialog" @cancel="spawnDialogVisible = false">
      <p>{{ $t('wildBoss.dialog.spawn.desc', { boss: spawnDialogBossName() }) }}</p>
      <a-checkbox v-model:checked="spawnDialogDeadOnly">{{ $t('wildBoss.dialog.batch.deadOnly') }}</a-checkbox>
      <div class="ch-picker">
        <label v-for="ch in matrix?.channels || []" :key="ch" class="ch-pick-item">
          <a-checkbox
            :model-value="isSpawnChChecked(ch)"
            :disabled="spawnDialogDeadOnly ? !isSpawnChDead(ch) : isSpawnChAlive(ch)"
            @change="(v: any) => onSpawnChCheck(ch, v)"
          />
          <span class="ch-pick-num">频道 {{ ch }}</span>
          <a-tag :color="spawnChTagColor(ch)">{{ spawnChStatus(ch) }}</a-tag>
          <span class="ch-detail">{{ spawnChDetail(ch) }}</span>
        </label>
      </div>
      <p class="ch-picked">{{ $t('wildBoss.dialog.spawn.picked', { count: spawnDialogChecked.length }) }}</p>
    </a-modal>

    <!-- 顶部批量操作确认弹窗 -->
    <a-modal v-model:visible="batchVisible" :title="batchDialogTitle" @ok="confirmGlobalBatch" @cancel="batchVisible = false">
      <p>{{ batchDialogDesc }}</p>
      <div class="batch-targets">
        <a-tag v-for="tg in batchPreview" :key="`${tg.defKey}-${tg.channelId}`" color="arcoblue">
          {{ defName(tg.defKey) }} · C{{ tg.channelId }}
        </a-tag>
      </div>
      <p class="ch-picked">{{ $t('wildBoss.dialog.spawn.picked', { count: batchPreview.length }) }}</p>
    </a-modal>

    <!-- Boss 详情弹窗 -->
    <a-modal v-model:visible="detailVisible" :title="$t('wildBoss.dialog.detail.title')" :footer="false" width="600px">
      <template v-if="detailRow">
        <div class="detail-head">
          <img class="detail-icon" :src="bossIconUrl(detailRow.mobId)" :alt="detailRow.name" />
          <div>
            <h3>{{ detailRow.name }} <a-tag color="purple">Lv.{{ detailRow.level }}</a-tag></h3>
            <div class="ch-detail">{{ detailRow.category }} · {{ detailRow.defKey }}</div>
          </div>
        </div>
        <a-descriptions :column="2" size="small" bordered>
          <a-descriptions-item :label="$t('wildBoss.mobId')">{{ detailRow.mobId }}</a-descriptions-item>
          <a-descriptions-item :label="$t('wildBoss.mapId')">{{ detailRow.mapId }}</a-descriptions-item>
          <a-descriptions-item :label="$t('wildBoss.detail.maxHp')">{{ formatNum(detailRow.maxHp) }}</a-descriptions-item>
          <a-descriptions-item :label="$t('wildBoss.interval')">{{ formatDuration(detailRow.effectiveIntervalSec) }}（基准 {{ formatDuration(detailRow.baseIntervalSec) }}）</a-descriptions-item>
          <a-descriptions-item :label="$t('wildBoss.detail.spawnStrategy')">{{ defSpawnStrategy(detailRow.defKey) }}</a-descriptions-item>
          <a-descriptions-item :label="$t('wildBoss.detail.announce')">{{ defAnnounce(detailRow.defKey) ? $t('wildBoss.detail.yes') : $t('wildBoss.detail.no') }}</a-descriptions-item>
        </a-descriptions>
        <div class="detail-channels">
          <h4>{{ $t('wildBoss.list.channels') }}</h4>
          <div class="ch-blocks">
            <a-tooltip v-for="ch in matrix?.channels || []" :key="ch" :content="chTip(detailRow, ch)">
              <span class="ch-block detail-ch-block" :class="chBlockClass(detailRow, ch)">{{ ch }}</span>
            </a-tooltip>
          </div>
        </div>
      </template>
    </a-modal>
  </div>
</template>

<script setup lang="ts">
import { computed, onBeforeUnmount, onMounted, reactive, ref } from 'vue';
import { Message } from '@arco-design/web-vue';
import type { TableColumnData } from '@arco-design/web-vue/es/table/interface';
import { useI18n } from 'vue-i18n';
import Breadcrumb from '@/components/breadcrumb/index.vue';
import {
  getWildBossDefs, getWildBossStates, getWildBossMatrix, isWildBossManagerEnabled,
  wildBossBatchSpawn, wildBossDelay, wildBossSetEnabled, wildBossSetInterval, getWildBossKills,
  type WildBossDefVO, type WildBossStateVO, type WildBossMatrixVO, type WildBossKillRow, type WildBossOpReq,
} from '@/api/wildBoss';

const { t } = useI18n();
const $t = (key: string | number, params?: Record<string, any>) => {
  const text = t(String(key));
  if (!params) return text;
  return text.replace(/\{(\w+)\}/g, (_, k) => String(params[k] ?? ''));
};

const defs = ref<WildBossDefVO[]>([]);
const states = ref<Array<WildBossStateVO & { key: string }>>([]);
const matrix = ref<WildBossMatrixVO | null>(null);
const selectedWorld = ref(0);
const batchVisible = ref(false);
const batchBusy = ref(false);
const batchMode = ref<'respawn' | 'disable'>('respawn');
const spawnDialogVisible = ref(false);
const spawnDialogDefKey = ref('');
const spawnDialogCh = ref<number | null>(null);
const spawnDialogChecked = ref<number[]>([]);
const spawnDialogDeadOnly = ref(true);
const detailVisible = ref(false);
const detailRow = ref<BossRow | null>(null);
const iconUrls = reactive<Record<number, string>>({});
const kills = ref<WildBossKillRow[]>([]);
const stateLoading = ref(false);
const killLoading = ref(false);
const managerEnabled = ref(true);
const autoPoll = ref(true);
let pollTimer: number | undefined;
const now = ref(Date.now());
let tickTimer: number | undefined;

const killColumns: TableColumnData[] = [
  { title: $t('wildBoss.boss'), slotName: 'boss', width: 120 },
  { title: $t('wildBoss.world'), slotName: 'killWorld', width: 110 },
  { title: $t('wildBoss.channel'), dataIndex: 'channelId', width: 60 },
  { title: $t('wildBoss.col.killedAt'), dataIndex: 'killedAt', width: 170 },
  { title: $t('wildBoss.col.respawnAt'), dataIndex: 'respawnAt', width: 170 },
  { title: $t('wildBoss.lastKiller'), slotName: 'killer', width: 160 },
  { title: $t('wildBoss.col.party'), dataIndex: 'partyId', width: 90 },
  { title: $t('wildBoss.col.participants'), slotName: 'participants' },
];

const defColumns: TableColumnData[] = [
  { title: $t('wildBoss.boss'), dataIndex: 'name', width: 140 },
  { title: 'defKey', dataIndex: 'defKey', width: 160 },
  { title: $t('wildBoss.category'), dataIndex: 'category', width: 130 },
  { title: $t('wildBoss.mobId'), dataIndex: 'mobId', width: 100 },
  { title: $t('wildBoss.mapId'), dataIndex: 'mapId', width: 100 },
  { title: $t('wildBoss.interval'), dataIndex: 'baseIntervalSec', width: 100, render: ({ record }: { record: any }) => formatDuration(record.baseIntervalSec) },
  { title: '坐标策略', dataIndex: 'spawnStrategy', width: 100, render: ({ record }: { record: any }) => record.spawnStrategy === 'FIXED' ? 'FIXED（固定点）' : record.spawnStrategy === 'RANDOM' ? 'RANDOM（随机）' : record.spawnStrategy },
];

const killFilter = reactive<{
  defKey?: string; worldId?: number; channelId?: number; killerCid?: number; killerName?: string;
  mvp?: boolean; range?: string[];
}>({});
const killPagination = reactive({ total: 0, current: 1, pageSize: 20, showTotal: true });
const delayVisible = ref(false);
const intervalVisible = ref(false);
const delayText = ref('00:10:00');
const intervalText = ref('03:00:00');
let opTarget: WildBossStateVO | null = null;

// ---- 列表视图辅助 ----
type BossRow = WildBossMatrixVO['rows'][number];
type MatrixCell = BossRow['cells'][string];
type Target = { defKey: string; channelId: number };

// ---- 图标（服务端本地 game-assets/mob/<id>.png；dev 模式 Vite 不代理该路径，需指向后端 8686）----
function bossIconUrl(mobId: number) {
  if (!iconUrls[mobId]) {
    const base = import.meta.env.DEV ? (import.meta.env.VITE_API_BASE_URL || 'http://localhost:8686') : '';
    iconUrls[mobId] = `${base}/game-assets/mob/${mobId}.png`;
  }
  return iconUrls[mobId];
}
function onIconError(ev: Event, _mobId: number) {
  // 2026-12-07 用户指令：boss 图片只取服务端本地 game-assets，缺失即隐藏，不走 CDN
  const img = ev.target as HTMLImageElement;
  if (img) img.style.visibility = 'hidden';
}

/** 间隔格式化：秒 → 时分秒（>60s 按 mm:ss，>60min 按 h:mm:ss）。 */
function formatDuration(sec: number) {
  sec = Math.max(0, Math.floor(sec || 0));
  const h = Math.floor(sec / 3600);
  const m = Math.floor((sec % 3600) / 60);
  const s = sec % 60;
  if (h > 0) return `${h}:${String(m).padStart(2, '0')}:${String(s).padStart(2, '0')}`;
  return `${String(m).padStart(2, '0')}:${String(s).padStart(2, '0')}`;
}
/** 时分秒输入 → 秒（修改弹窗保存时用）。 */
function parseDuration(text: string) {
  const parts = String(text || '').split(':').map((p) => parseInt(p, 10) || 0);
  if (parts.length === 3) return parts[0] * 3600 + parts[1] * 60 + parts[2];
  if (parts.length === 2) return parts[0] * 60 + parts[1];
  return parts[0] || 0;
}

// ---- 详情 ----
function openDetail(row: BossRow) { detailRow.value = row; detailVisible.value = true; }
function defSpawnStrategy(defKey: string) { return defs.value.find((d) => d.defKey === defKey)?.spawnStrategy || '-'; }
function defAnnounce(defKey: string) { return defs.value.find((d) => d.defKey === defKey)?.announce || false; }

function statusShort(st?: string) {
  return st === 'ALIVE' ? $t('wildBoss.status.ALIVE') : st === 'DEAD' ? $t('wildBoss.matrix.dead') : st === 'DISABLED' ? $t('wildBoss.status.DISABLED') : '-';
}
function hpShort(hp: number, max: number) {
  if (!max) return '-';
  return `${Math.round((hp / max) * 100)}%`;
}
function countdownMs(ts: number) {
  if (!ts) return '-';
  const diff = ts - now.value;
  if (diff <= 0) return '00:00:00';
  const sec = Math.floor(diff / 1000);
  return `${String(Math.floor(sec / 3600)).padStart(2, '0')}:${String(Math.floor((sec % 3600) / 60)).padStart(2, '0')}:${String(sec % 60).padStart(2, '0')}`;
}
function formatTime(ms: number) {
  if (!ms) return '-';
  return new Date(ms).toLocaleString('zh-CN', { hour12: false });
}
function formatNum(n: number) { return (n || 0).toLocaleString('zh-CN'); }
function defName(key: string) { return defs.value.find((d) => d.defKey === key)?.name || key; }
/** 大区显示：id + 名称（event_message，如 XiaoYE）；后端未提供名称时退化为 id。 */
function worldLabel(w: number) {
  const n = matrix.value?.worldNames?.[String(w)];
  return n ? `大区 ${w}（${n}）` : `大区 ${w}`;
}

function cellOf(row: BossRow, ch: number): MatrixCell | undefined { return row.cells[String(ch)]; }
function aliveCount(row: BossRow) { return (matrix.value?.channels || []).filter((c) => cellOf(row, c)?.status === 'ALIVE').length; }
function deadCount(row: BossRow) { return (matrix.value?.channels || []).filter((c) => cellOf(row, c)?.status === 'DEAD').length; }
function disabledCount(row: BossRow) { return (matrix.value?.channels || []).filter((c) => cellOf(row, c)?.status === 'DISABLED').length; }
function chBlockClass(row: BossRow, ch: number) {
  const st = cellOf(row, ch)?.status;
  return st === 'ALIVE' ? 'blk-alive' : st === 'DEAD' ? 'blk-dead' : st === 'DISABLED' ? 'blk-disabled' : 'blk-none';
}
function chTip(row: BossRow, ch: number) {
  const c = cellOf(row, ch);
  if (!c) return `频道 ${ch}: 无数据`;
  if (c.status === 'ALIVE') return `频道 ${ch} 存活 HP ${formatNum(c.hp)}/${formatNum(c.maxHp)}`;
  return `频道 ${ch} ${statusShort(c.status)} 下次 ${formatTime(c.nextSpawnAt)}${c.lastKillAt ? ` · 上次击杀 ${c.lastKillerName || '-'}` : ''}`;
}
function latestKill(row: BossRow): MatrixCell | undefined {
  const cells = (matrix.value?.channels || []).map((c) => cellOf(row, c)).filter(Boolean) as MatrixCell[];
  return cells.filter((c) => c.lastKillAt).sort((a, b) => b.lastKillAt - a.lastKillAt)[0];
}

const listColumns = computed<TableColumnData[]>(() => {
  const chs = matrix.value?.channels || [];
  const range = chs.length ? `(${chs[0]}-${chs[chs.length - 1]}，共${chs.length}个)` : '';
  return [
    { title: '', slotName: 'icon', width: 46 },
    { title: $t('wildBoss.boss'), slotName: 'boss', width: 150 },
    { title: $t('wildBoss.detail.level'), slotName: 'level', width: 70 },
    { title: $t('wildBoss.category'), dataIndex: 'category', width: 100 },
    { title: $t('wildBoss.list.basic'), slotName: 'basic', width: 160 },
    { title: $t('wildBoss.interval'), slotName: 'interval', width: 80 },
    { title: $t('wildBoss.list.stat'), slotName: 'stat', width: 160 },
    { title: $t('wildBoss.list.channels') + range, slotName: 'channels', width: 320 },
    { title: $t('wildBoss.lastKill'), slotName: 'lastkill', width: 180 },
    { title: '操作', slotName: 'ops', width: 260 },
  ];
});

// ---- 单个 Boss 刷新弹窗 ----
function spawnDialogBossName() { return defName(spawnDialogDefKey.value); }
function spawnRow(): BossRow | undefined { return matrix.value?.rows.find((r) => r.defKey === spawnDialogDefKey.value); }
function isSpawnChAlive(ch: number) { const st = cellOf(spawnRow() as BossRow, ch)?.status; return st === 'ALIVE' || st === 'DISABLED' || !st; }
function isSpawnChDead(ch: number) { return cellOf(spawnRow() as BossRow, ch)?.status === 'DEAD'; }
function spawnChTagColor(ch: number) {
  const st = cellOf(spawnRow() as BossRow, ch)?.status;
  return st === 'ALIVE' ? 'green' : st === 'DEAD' ? 'red' : 'gray';
}
function spawnChStatus(ch: number) { return statusShort(cellOf(spawnRow() as BossRow, ch)?.status); }
function spawnChDetail(ch: number) {
  const c = cellOf(spawnRow() as BossRow, ch);
  if (!c) return '-';
  return c.status === 'ALIVE' ? `HP ${hpShort(c.hp, c.maxHp)}` : `下次 ${countdownMs(c.nextSpawnAt)}`;
}
function isSpawnChChecked(ch: number) { return spawnDialogChecked.value.includes(ch); }
function onSpawnChCheck(ch: number, checked: boolean) {
  const next = spawnDialogChecked.value.filter((c) => c !== ch);
  if (checked) next.push(ch);
  spawnDialogChecked.value = next;
}
function openSpawnDialog(row: BossRow, ch?: number) {
  spawnDialogDefKey.value = row.defKey;
  spawnDialogDeadOnly.value = true;
  spawnDialogChecked.value = (matrix.value?.channels || []).filter((c) => isSpawnChDead(c));
  if (typeof ch === 'number' && isSpawnChDead(ch) && !spawnDialogChecked.value.includes(ch)) spawnDialogChecked.value.push(ch);
  spawnDialogVisible.value = true;
}
function openDelayForBoss(row: BossRow) {
  const ch = matrix.value?.channels?.[0];
  const st = states.value.find((s) => s.defKey === row.defKey && s.channelId === ch && s.worldId === (matrix.value?.worldId || 0));
  if (st) openDelay(st);
}
function openIntervalForBoss(row: BossRow) {
  const ch = matrix.value?.channels?.[0];
  const st = states.value.find((s) => s.defKey === row.defKey && s.channelId === ch && s.worldId === (matrix.value?.worldId || 0));
  if (st) openInterval(st);
}
async function confirmSpawnDialog() {
  const defKey = spawnDialogDefKey.value;
  const targets: Target[] = spawnDialogChecked.value.map((channelId) => ({ defKey, channelId }));
  spawnDialogVisible.value = false;
  if (!targets.length) { Message.info($t('wildBoss.dialog.spawn.none')); return; }
  try {
    const n = await wildBossBatchSpawn({ worldId: matrix.value?.worldId || 0, targets } as any);
    Message.success($t('wildBoss.msg.batchDone', { count: n.data ?? 0 }));
    setTimeout(refreshAll, 400);
  } catch (e) { Message.error($t('wildBoss.msg.fail')); }
}

// ---- 顶部批量操作 ----
const batchPreview = computed<Target[]>(() => {
  const rows = matrix.value?.rows || [];
  const chs = matrix.value?.channels || [];
  if (batchMode.value === 'respawn') {
    const out: Target[] = [];
    rows.forEach((r) => chs.forEach((c) => { if (cellOf(r, c)?.status === 'DEAD') out.push({ defKey: r.defKey, channelId: c }); }));
    return out;
  }
  const out: Target[] = [];
  rows.forEach((r) => chs.forEach((c) => { const st = cellOf(r, c)?.status; if (st === 'ALIVE' || st === 'DEAD') out.push({ defKey: r.defKey, channelId: c }); }));
  return out;
});
const batchDialogTitle = computed(() => batchMode.value === 'respawn' ? $t('wildBoss.btn.batchRespawnDead') : $t('wildBoss.btn.batchDisableAlive'));
const batchDialogDesc = computed(() => $t('wildBoss.dialog.batch.desc', { count: batchPreview.value.length, world: selectedWorld.value }));
function openGlobalBatch(mode: 'respawn' | 'disable') { batchMode.value = mode; batchVisible.value = true; }
async function confirmGlobalBatch() {
  batchVisible.value = false;
  const targets = batchPreview.value;
  if (!targets.length) { Message.info($t('wildBoss.dialog.spawn.none')); return; }
  batchBusy.value = true;
  try {
    if (batchMode.value === 'respawn') {
      const n = await wildBossBatchSpawn({ worldId: matrix.value?.worldId || 0, targets } as any);
      Message.success($t('wildBoss.msg.batchDone', { count: n.data ?? 0 }));
    } else {
      let ok = 0;
      for (const tg of targets) {
        try { await wildBossSetEnabled({ worldId: matrix.value?.worldId || 0, channelId: tg.channelId, defKey: tg.defKey, enabled: false } as any); ok++; } catch (e) { /* 单条失败继续 */ }
      }
      Message.success($t('wildBoss.msg.batchDone', { count: ok }));
    }
    setTimeout(refreshAll, 500);
  } catch (e) { Message.error($t('wildBoss.msg.fail')); }
  finally { batchBusy.value = false; }
}
function onWorldChange() { loadMatrix(); }
function clearSelection() { /* 无全局勾选，仅占位兼容 */ }

async function loadDefs() {
  try {
    const res = await getWildBossDefs();
    defs.value = (res.data || []) as WildBossDefVO[];
  } catch (e) {
    Message.error($t('wildBoss.msg.fail'));
  }
}
async function loadStates() {
  // 保留：延迟/改间隔弹窗依赖单行 state；矩阵加载时同步刷新
  stateLoading.value = true;
  try {
    const res = await getWildBossStates();
    const list = (res.data || []) as WildBossStateVO[];
    states.value = list.map((s) => ({ ...s, key: `${s.worldId}:${s.channelId}:${s.defKey}` }));
  } catch (e) {
    Message.error($t('wildBoss.msg.fail'));
  } finally {
    stateLoading.value = false;
  }
}
async function loadMatrix() {
  stateLoading.value = true;
  try {
    const res = await getWildBossMatrix(selectedWorld.value);
    matrix.value = (res.data || null) as WildBossMatrixVO | null;
    if (matrix.value && matrix.value.worldId) selectedWorld.value = matrix.value.worldId;
  } catch (e) {
    Message.error($t('wildBoss.msg.fail'));
  } finally {
    stateLoading.value = false;
  }
}
async function loadEnabled() {
  try {
    const res = await isWildBossManagerEnabled();
    managerEnabled.value = Boolean(res.data);
  } catch (e) {
    managerEnabled.value = false;
  }
}
async function loadKills() {
  killLoading.value = true;
  try {
    const data = {
      defKey: killFilter.defKey || undefined,
      worldId: killFilter.worldId,
      channelId: killFilter.channelId,
      killerCid: killFilter.killerCid || undefined,
      killerName: killFilter.killerName || undefined,
      mvp: killFilter.mvp || undefined,
      from: killFilter.range?.[0],
      to: killFilter.range?.[1],
      offset: (killPagination.current - 1) * killPagination.pageSize,
      limit: killPagination.pageSize,
    };
    const res = await getWildBossKills(data as any);
    kills.value = (res.data || []) as WildBossKillRow[];
    killPagination.total = kills.value.length;
  } catch (e) {
    Message.error($t('wildBoss.msg.fail'));
  } finally {
    killLoading.value = false;
  }
}
function resetKillFilter() {
  killFilter.defKey = undefined;
  killFilter.worldId = undefined;
  killFilter.channelId = undefined;
  killFilter.killerCid = undefined;
  killFilter.killerName = undefined;
  killFilter.mvp = undefined;
  killFilter.range = undefined;
  killPagination.current = 1;
  loadKills();
}
function onKillPage(page: number) {
  killPagination.current = page;
  loadKills();
}
function onTabChange(key: string | number) {
  if (String(key) === 'kill') loadKills();
}

function opReq(rec: WildBossStateVO): WildBossOpReq {
  return { worldId: rec.worldId, channelId: rec.channelId, defKey: rec.defKey };
}
function openDelay(rec: WildBossStateVO) {
  opTarget = rec;
  delayText.value = formatDuration(600);
  delayVisible.value = true;
}
async function confirmDelay() {
  if (!opTarget) return;
  try {
    await wildBossDelay({ ...opReq(opTarget), seconds: parseDuration(delayText.value) } as any);
    Message.success($t('wildBoss.msg.ok'));
    delayVisible.value = false;
    setTimeout(refreshAll, 500);
  } catch (e) { Message.error($t('wildBoss.msg.fail')); }
}
function openInterval(rec: WildBossStateVO) {
  opTarget = rec;
  intervalText.value = formatDuration(rec.baseIntervalSec || 10800);
  intervalVisible.value = true;
}
async function confirmInterval() {
  if (!opTarget) return;
  try {
    await wildBossSetInterval({ ...opReq(opTarget), seconds: parseDuration(intervalText.value) } as any);
    Message.success($t('wildBoss.msg.ok'));
    intervalVisible.value = false;
    setTimeout(refreshAll, 500);
  } catch (e) { Message.error($t('wildBoss.msg.fail')); }
}
function refreshAll() { loadStates(); loadMatrix(); }

onMounted(() => {
  loadEnabled();
  loadDefs();
  refreshAll();
  // 每秒更新倒计时显示（纯前端，不请求服务端）
  tickTimer = window.setInterval(() => { now.value = Date.now(); }, 1000);
  // 管理端 1 分钟轮询状态（用户确认：无客户端推送，减轻服务端压力）
  pollTimer = window.setInterval(() => { if (autoPoll.value) refreshAll(); }, 60000);
});
onBeforeUnmount(() => {
  if (pollTimer) window.clearInterval(pollTimer);
  if (tickTimer) window.clearInterval(tickTimer);
});
</script>

<script lang="ts">
export default { name: 'WildBoss' };
</script>

<style scoped>
.container { padding: 0; }
.general-card { min-height: 600px; }
.matrix-toolbar { margin-bottom: 12px; padding: 8px 12px; background: var(--color-fill-1); border-radius: 4px; }
.matrix-hint { color: var(--color-text-3); font-size: 12px; }
.boss-cell { display: flex; flex-direction: column; line-height: 1.3; }
.boss-sub { color: var(--color-text-3); font-size: 11px; }
.ch-blocks { display: grid; grid-template-columns: repeat(10, 1fr); gap: 3px; max-width: 300px; }
.ch-block { display: inline-flex; align-items: center; justify-content: center; height: 20px; border-radius: 3px; border: 1px solid var(--color-border-2); font-size: 11px; cursor: pointer; user-select: none; }
.blk-alive { background: var(--color-success-light-2); color: var(--color-success-7); border-color: var(--color-success-3); }
.blk-dead { background: var(--color-danger-light-2); color: var(--color-danger-7); border-color: var(--color-danger-3); }
.blk-disabled { background: var(--color-fill-2); color: var(--color-text-3); }
.blk-none { background: var(--color-fill-1); color: var(--color-text-4); }
.ch-picker { display: grid; grid-template-columns: repeat(2, 1fr); gap: 6px; max-height: 340px; overflow: auto; }
.ch-pick-item { display: flex; align-items: center; gap: 6px; padding: 4px 6px; background: var(--color-fill-1); border-radius: 4px; }
.ch-pick-num { min-width: 56px; }
.ch-detail { color: var(--color-text-3); font-size: 11px; }
.ch-picked { margin-top: 8px; color: var(--color-text-2); }
.batch-targets { margin-top: 8px; max-height: 140px; overflow: auto; color: var(--color-text-2); }
.boss-icon { width: 32px; height: 32px; object-fit: contain; border-radius: 4px; background: var(--color-fill-2); }
.basic-cell { display: flex; flex-direction: column; font-size: 11px; color: var(--color-text-3); line-height: 1.5; }
.detail-head { display: flex; align-items: center; gap: 14px; margin-bottom: 16px; }
.detail-icon { width: 56px; height: 56px; object-fit: contain; border-radius: 6px; background: var(--color-fill-2); }
.detail-channels { margin-top: 16px; }
.detail-channels h4 { margin-bottom: 8px; font-size: 13px; }
.detail-ch-block { width: 26px; height: 22px; font-size: 12px; }
</style>
