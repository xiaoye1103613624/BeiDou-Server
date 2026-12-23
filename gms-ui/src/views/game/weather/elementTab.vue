<template>
  <div class="element-tab">
    <a-alert type="info" show-icon banner
      message="天气 × 元素规则 / 现象强度（0x3742）"
      description="规则表（weather_element_rule）控制天气对元素的伤害倍率；下方快捷栏按 EL_* 现象写服务端强度（0..3），客户端实时渲染：大风/霾/扬沙/冰雹/霜冻/结冰/积雪/雷暴/光线等。" />
    <a-row :gutter="16" style="margin-top: 16px">
      <a-col :span="14">
        <a-card title="倍率规则" size="small">
          <a-space style="margin-bottom: 8px">
            <a-button type="primary" size="small" @click="openNew">新增规则</a-button>
            <a-button size="small" :loading="loading" @click="load">刷新</a-button>
            <a-button size="small" status="warning" :loading="reloading" @click="reload">热重载</a-button>
          </a-space>
          <a-table :data="rows" :columns="columns" :pagination="false" size="small" :scroll="{ y: 420 }" row-key="id">
            <template #enabled="{ record }">
              <a-tag :color="record.enabled === 0 ? 'gray' : 'green'">{{ record.enabled === 0 ? '停用' : '启用' }}</a-tag>
            </template>
            <template #operate="{ record }">
              <a-space>
                <a-link @click="openEdit(record)">编辑</a-link>
                <a-popconfirm title="确认删除该规则？" @confirm="remove(record)">
                  <a-link status="danger">删除</a-link>
                </a-popconfirm>
              </a-space>
            </template>
          </a-table>
        </a-card>
      </a-col>
      <a-col :span="10">
        <a-card title="EL_* 现象强度（快捷）" size="small">
          <a-form :model="form" :auto-label-width="true" size="small">
            <a-form-item v-for="e in elementNames" :key="e.key" :label="e.label">
              <a-input-number v-model="form[e.key]" :min="0" :max="3" style="width: 100%" />
            </a-form-item>
            <a-form-item>
              <a-space>
                <a-button type="primary" size="small" :loading="saving" @click="saveElements">写入并广播</a-button>
                <a-button size="small" @click="loadElements">刷新</a-button>
              </a-space>
            </a-form-item>
          </a-form>
          <p style="color:#999;font-size:12px">
            写入后服务端按 0x3742 广播给在线玩家；客户端按强度实时改变风/霾/沙/冰雹/霜冻/积雪/雷暴/光线表现。
          </p>
        </a-card>
      </a-col>
    </a-row>

    <a-modal v-model:visible="dialog" :title="editing ? '编辑规则' : '新增规则'" @ok="submit" :confirm-loading="saving">
      <a-form :model="draft" :auto-label-width="true">
        <a-form-item label="天空 skyId"><a-input-number v-model="draft.skyId" :min="0" :max="9" /></a-form-item>
        <a-form-item label="元素 element"><a-input-number v-model="draft.element" :min="0" :max="15" /></a-form-item>
        <a-form-item label="作用域 scope"><a-input-number v-model="draft.scope" :min="0" :max="2" /></a-form-item>
        <a-form-item label="倍率"><a-input-number v-model="draft.multiplier" :min="0" :step="0.1" /></a-form-item>
        <a-form-item label="启用"><a-switch v-model="draft.enabled" :checked-value="1" :unchecked-value="0" /></a-form-item>
        <a-form-item label="备注"><a-input v-model="draft.remark" allow-clear /></a-form-item>
      </a-form>
    </a-modal>
  </div>
</template>

<script lang="ts" setup>
import { reactive, ref, computed, onMounted } from 'vue';
import { Message } from '@arco-design/web-vue';
import {
  getElementRules, saveElementRule, deleteElementRule, reloadElementRules,
  type WeatherElementRuleRecord,
  getWeatherV2Status, saveV2Elements,
} from '../../../api/weather';

const loading = ref(false);
const reloading = ref(false);
const saving = ref(false);
const rows = ref<WeatherElementRuleRecord[]>([]);
const dialog = ref(false);
const editing = ref(false);

const columns = [
  { title: 'ID', dataIndex: 'id', width: 70 },
  { title: '天空', dataIndex: 'skyId', width: 70 },
  { title: '元素', dataIndex: 'element', width: 70 },
  { title: '作用域', dataIndex: 'scope', width: 80 },
  { title: '倍率', dataIndex: 'multiplier', width: 90 },
  { title: '状态', slotName: 'enabled', width: 90 },
  { title: '备注', dataIndex: 'remark' },
  { title: '操作', slotName: 'operate', width: 140 },
];

const elementNames = [
  { key: 'fog', label: '雾 (FOG)' }, { key: 'haze', label: '霾/烟幕 (HAZE)' },
  { key: 'sand', label: '扬沙 (SAND)' }, { key: 'wind', label: '大风 (WIND)' },
  { key: 'tornado', label: '龙卷' }, { key: 'hail', label: '冰雹/霰' },
  { key: 'frost', label: '霜/雾凇' }, { key: 'ice', label: '结冰' },
  { key: 'snowCover', label: '积雪' }, { key: 'thunder', label: '雷暴' },
  { key: 'aurora', label: '极光' }, { key: 'rain', label: '降水补充' },
  { key: 'snowfall', label: '降雪补充' }, { key: 'dew', label: '露' }, { key: 'light', label: '光线' },
];
// 与后端 0x3742 的 EL_* 序号一一对应（WeatherTypes.h / WeatherElementPackets.IDX_*）
const elementKeys = ['fog','haze','sand','wind','tornado','hail','frost','ice','snowCover','thunder','aurora','rain','snowfall','dew','light','reserved'];
const form = reactive<Record<string, number>>({});
elementKeys.forEach((k) => (form[k] = 0));

const draft = reactive<WeatherElementRuleRecord>({
  skyId: 0, element: 0, scope: 0, multiplier: 1, enabled: 1, remark: '',
});

const load = async () => {
  loading.value = true;
  try {
    const res: any = await getElementRules();
    // 后端 ResultBody 信封：data 可能再包一层 data；兼容裸数组。
    const payload = res?.data ?? res;
    rows.value = Array.isArray(payload) ? payload : (payload?.data ?? []);
  } finally { loading.value = false; }
};
const reload = async () => {
  reloading.value = true;
  try { await reloadElementRules(); Message.success('规则已热重载'); await load(); }
  finally { reloading.value = false; }
};
const openNew = () => {
  editing.value = false;
  Object.assign(draft, { id: undefined, skyId: 0, element: 0, scope: 0, multiplier: 1, enabled: 1, remark: '' });
  dialog.value = true;
};
const openEdit = (r: WeatherElementRuleRecord) => {
  editing.value = true;
  Object.assign(draft, r);
  dialog.value = true;
};
const submit = async () => {
  saving.value = true;
  try { await saveElementRule({ ...draft }); Message.success('已保存'); dialog.value = false; await load(); }
  finally { saving.value = false; }
};
const remove = async (r: WeatherElementRuleRecord) => {
  if (r.id == null) return;
  await deleteElementRule(r.id); Message.success('已删除'); await load();
};
const loadElements = async () => {
  const res: any = await getWeatherV2Status();
  const els = res?.data?.elements || res?.elements || [];
  elementKeys.forEach((k, i) => (form[k] = els[i] ?? 0));
};
const saveElements = async () => {
  saving.value = true;
  try {
    const elements = elementKeys.map((k) => Number(form[k]) || 0);
    await saveV2Elements(elements);
    Message.success('现象强度已写入并广播');
  } finally { saving.value = false; }
};
onMounted(() => { load(); loadElements(); });
</script>

<script lang="ts">
export default { name: 'WeatherElementTab' };
</script>

<style scoped>
.element-tab { padding: 4px 0; }
</style>
