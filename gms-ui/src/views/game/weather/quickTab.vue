<template>
  <div>
    <!-- 两条引导（上一代 gms-ui 原文案移植） -->
    <a-alert type="info" closable style="margin-bottom: 8px">
      {{ $t('weather.hint.axes') }}
    </a-alert>
    <a-alert type="warning" closable style="margin-bottom: 16px">
      {{ $t('weather.hint.auto') }}
    </a-alert>

    <!-- 当前状态：wallClock / nightLevel / 等价指令（旧版有、s9 原缺） -->
    <div class="state-bar">
      <a-space wrap :size="12">
        <a-tag color="arcoblue">{{ $t('weather.status.clock') }}: {{ status?.clock ?? '-' }}</a-tag>
        <a-tag color="cyan">{{ $t('weather.wallClock') }}: {{ status?.wallClock ?? '-' }}</a-tag>
        <a-tag color="green">{{ $t('weather.nightLevel') }}: {{ nightLevelText }}</a-tag>
        <a-tag color="orange">{{ $t('weather.status.sky') }}: {{ status?.skyNameZh ?? status?.skyName ?? '-' }}</a-tag>
        <a-tag v-if="status?.timeFrozen" color="purple">{{ $t('weather.timeFrozen') }}</a-tag>
        <a-tag v-if="status?.skyForced" color="red">{{ $t('weather.skyForced') }}</a-tag>
        <a-tag v-if="status?.bareSky" color="gray">{{ $t('weather.status.bareSky') }}</a-tag>
      </a-space>
      <a-typography-text code>{{ status?.equivalentCommand || '-' }}</a-typography-text>
    </div>

    <!-- 双轴切换：时段 / 天空（可组合，组内互斥） -->
    <a-row :gutter="16" style="margin-bottom: 12px">
      <a-col :span="12">
        <a-card size="small" :title="$t('weather.group.time')">
          <a-radio-group v-model="form.time" style="display: flex; flex-wrap: wrap; gap: 6px">
            <a-radio v-for="o in timeOptions" :key="o.value" :value="o.value">{{ o.label }}</a-radio>
          </a-radio-group>
          <a-input
            v-if="form.time === 'clock'"
            v-model="form.clock"
            :placeholder="$t('weather.override.timePlaceholder')"
            allow-clear
            style="margin-top: 8px"
          />
        </a-card>
      </a-col>
      <a-col :span="12">
        <a-card size="small" :title="$t('weather.group.sky')">
          <a-radio-group v-model="form.sky" style="display: flex; flex-wrap: wrap; gap: 6px">
            <a-radio v-for="o in skyOptions" :key="o.value" :value="o.value">{{ o.label }}</a-radio>
          </a-radio-group>
        </a-card>
      </a-col>
    </a-row>

    <!-- 实时「将执行」预览 + 操作按钮 -->
    <div class="action-bar">
      <span>{{ $t('weather.preview') }}: <a-typography-text code>{{ previewCommand }}</a-typography-text></span>
      <a-space>
        <a-checkbox v-model="form.snap">{{ $t('weather.snap') }}</a-checkbox>
        <a-button :loading="loading" @click="onApply">{{ $t('button.submit') }}</a-button>
        <a-button type="primary" status="warning" :loading="applying" @click="onAuto">
          {{ $t('weather.auto') }}
        </a-button>
        <a-button @click="refreshStatus">{{ $t('weather.button.refreshState') }}</a-button>
      </a-space>
    </div>
  </div>
</template>

<script lang="ts" setup>
  import { computed, onMounted, reactive, ref } from 'vue';
  import { Message } from '@arco-design/web-vue';
  import { useI18n } from 'vue-i18n';
  import {
    applyWeather,
    getWeatherQuickStatus,
    WeatherApplyParams,
    WeatherQuickStatus,
  } from '@/api/weather';

  const { t } = useI18n();
  const status = ref<WeatherQuickStatus | null>(null);
  const loading = ref(false);
  const applying = ref(false);

  const form = reactive<WeatherApplyParams>({
    time: 'keep',
    sky: 'keep',
    clock: '',
    snap: true,
  });

  const timeOptions = computed(
    () =>
      status.value?.timeOptions ?? [
        { value: 'keep', label: t('weather.override.noChange') },
        { value: 'day', label: t('weather.override.quick.day') },
        { value: 'dusk', label: t('weather.override.quick.dusk') },
        { value: 'night', label: t('weather.override.quick.night') },
        { value: 'dawn', label: t('weather.override.quick.dawn') },
      ]
  );
  const skyOptions = computed(
    () =>
      status.value?.skyOptions ?? [
        { value: 'keep', label: t('weather.override.noChange') },
      ]
  );

  const nightLevelText = computed(() => {
    const n = status.value?.nightLevel;
    return n == null ? '-' : `${Math.round(n * 100)}%`;
  });

  // 上一代 index.vue:176-215 previewCommand 逐条移植
  const previewCommand = computed(() => {
    const parts: string[] = ['!weather'];
    if (form.time === 'release' && form.sky === 'release') return '!weather auto';
    if (form.time === 'clock') {
      const c = (form.clock ?? '').trim();
      if (c) parts.push(c);
    } else if (form.time !== 'keep' && form.time !== 'release') {
      parts.push(form.time as string);
    }
    if (form.sky !== 'keep' && form.sky !== 'release') {
      parts.push(form.sky as string);
    }
    if (form.time === 'release' && form.sky === 'keep') return t('weather.preview.releaseTime');
    if (form.sky === 'release' && form.time === 'keep') return t('weather.preview.releaseSky');
    if (form.time === 'release' && form.sky !== 'keep' && form.sky !== 'release') {
      return `${t('weather.preview.releaseTime')} + ${form.sky}`;
    }
    if (form.sky === 'release' && form.time !== 'keep' && form.time !== 'release') {
      return `!weather ${form.time === 'clock' ? (form.clock ?? '').trim() : form.time} + ${t('weather.preview.releaseSky')}`;
    }
    if (parts.length === 1) return t('weather.preview.empty');
    return parts.join(' ');
  });

  const refreshStatus = async () => {
    try {
      const { data } = await getWeatherQuickStatus();
      status.value = data;
    } catch {
      Message.error(t('weather.message.statusFailed'));
    }
  };

  const onApply = async () => {
    if (form.time === 'keep' && form.sky === 'keep') {
      Message.warning(t('weather.preview.empty'));
      return;
    }
    loading.value = true;
    try {
      await applyWeather({ ...form });
      Message.success(t('weather.message.applySuccess'));
      await refreshStatus();
      emitRefresh();
    } catch {
      Message.error(t('weather.message.applyFailed'));
    } finally {
      loading.value = false;
    }
  };

  const onAuto = async () => {
    applying.value = true;
    try {
      await applyWeather({ auto: true, snap: true });
      Message.success(t('weather.auto.success'));
      form.time = 'keep';
      form.sky = 'keep';
      await refreshStatus();
      emitRefresh();
    } catch {
      Message.error(t('weather.message.applyFailed'));
    } finally {
      applying.value = false;
    }
  };

  // 通知父组件刷新顶部状态条
  const emit = defineEmits<{ (e: 'refresh-state'): void }>();
  const emitRefresh = () => emit('refresh-state');

  onMounted(refreshStatus);
</script>

<script lang="ts">
  export default { name: 'WeatherQuickTab' };
</script>

<style scoped lang="less">
  .state-bar {
    display: flex;
    justify-content: space-between;
    align-items: center;
    flex-wrap: wrap;
    gap: 8px;
    margin-bottom: 12px;
    padding: 8px 12px;
    border-radius: 4px;
    background: var(--color-fill-2);
  }
  .action-bar {
    display: flex;
    justify-content: space-between;
    align-items: center;
    flex-wrap: wrap;
    gap: 10px;
    padding: 10px 0;
  }
</style>
