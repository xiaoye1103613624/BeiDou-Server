<template>
  <div class="climate-tab">
    <a-alert
      type="info"
      show-icon
      message="天气系统 V2 · 气候总览"
      description="季节 × 二十四节气 × 早中晚凌晨 × 气象现象 由服务端权威推导；客户端按 flags/0x3742 渲染。夏天下雪等冲突已在服务端 roll 层拦截。"
      banner
    />

    <a-row :gutter="16" style="margin-top: 16px">
      <a-col :span="12">
        <a-card title="当前时刻" size="small">
          <a-descriptions :column="1" bordered size="small">
            <a-descriptions-item label="季节">{{ status?.season || '-' }}</a-descriptions-item>
            <a-descriptions-item label="节气">{{ status?.solarTerm || '-' }}（#{{ status?.solarTermId ?? '-' }}）</a-descriptions-item>
            <a-descriptions-item label="时段">{{ bandName(status?.timeBand) }}</a-descriptions-item>
            <a-descriptions-item label="时刻">{{ hhmm(status?.minuteOfDay) }}</a-descriptions-item>
            <a-descriptions-item label="游戏日期">{{ dateText(status?.gameDate) }}</a-descriptions-item>
            <a-descriptions-item label="夜色强度">{{ pct(status?.nightLevel) }}</a-descriptions-item>
            <a-descriptions-item label="冷暖季">{{ status?.seasonCold ? '冷季' : '暖季' }}</a-descriptions-item>
            <a-descriptions-item label="当前天空">{{ skyName(status?.sky) }}</a-descriptions-item>
          </a-descriptions>
          <a-button size="small" style="margin-top: 12px" @click="load" :loading="loading">刷新</a-button>
        </a-card>
      </a-col>

      <a-col :span="12">
        <a-card title="气象现象强度（0x3742）" size="small">
          <a-list :data-source="elementRows" size="small" bordered>
            <template #renderItem="{ item }">
              <a-list-item>
                <span style="min-width: 120px">{{ item.name }}</span>
                <a-progress :percent="item.percent" :steps="4" :show-info="false" style="flex: 1" />
                <span style="width: 36px; text-align: right">{{ item.level }}</span>
              </a-list-item>
            </template>
          </a-list>
          <p style="color: #999; font-size: 12px; margin-top: 8px">
            现象强度由"气候日历矩阵"按季节/节气/时段自动推导；GM 显式时段/天空 override 可覆盖。
            完整日历编辑界面将在后端气候规则表（P3/P4）落地后开放。
          </p>
        </a-card>
      </a-col>
    </a-row>
  </div>
</template>

<script lang="ts" setup>
import { ref, computed, onMounted } from 'vue';
import { getWeatherV2Status, type WeatherV2Status } from '../../../api/weather';

const status = ref<WeatherV2Status | null>(null);
const loading = ref(false);

const ELEMENT_NAMES = ['雾', '霾/烟幕', '扬沙', '大风', '龙卷', '冰雹/霰', '霜/雾凇', '结冰/冰针',
  '积雪', '雷暴', '极光', '降水补充', '降雪补充', '露', '光线', '预留'];

const elementRows = computed(() => {
  const els = status.value?.elements || [];
  return ELEMENT_NAMES.map((name, i) => {
    const level = els[i] ?? 0;
    return { name, level, percent: Math.round(level / 3 * 100) };
  }).filter((r) => r.level > 0);
});

function bandName(b?: number) {
  return ['凌晨', '早晨', '正午', '晚间/夜'][b ?? 0] || '-';
}
function hhmm(m?: number) {
  if (m == null) return '-';
  return `${String(Math.floor(m / 60)).padStart(2, '0')}:${String(m % 60).padStart(2, '0')}`;
}
function dateText(d?: number) {
  if (!d || d < 100) return '-';
  return `${String(Math.floor(d / 100)).padStart(2, '0')}月${String(d % 100).padStart(2, '0')}日`;
}
function pct(v?: number) {
  return v == null ? '-' : `${Math.round(v * 100)}%`;
}
function skyName(id?: number) {
  return ['晴朗', '下雨', '下雪', '阴天', '暴风雨', '暴风雪', '落叶', '樱花', '沙尘暴'][id ?? 0] || '-';
}
async function load() {
  loading.value = true;
  try {
    const res: any = await getWeatherV2Status();
    status.value = res?.data ?? res ?? null;
  } finally {
    loading.value = false;
  }
}
onMounted(load);
</script>

<style scoped>
.climate-tab { padding: 4px 0; }
</style>
