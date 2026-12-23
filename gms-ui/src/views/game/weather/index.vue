<template>
  <div class="container">
    <Breadcrumb />
    <a-card class="general-card" :title="$t('menu.game.weather')">
      <!-- 当前状态条 + 手动 reload -->
      <div class="status-bar">
        <a-space wrap :size="12">
          <a-tag color="arcoblue">{{ $t('weather.status.clock') }}:
            {{ state?.clock ?? '-' }}</a-tag>
          <a-tag color="cyan">{{ $t('weather.wallClock') }}:
            {{ state?.wallClock ?? '-' }}</a-tag>
          <a-tag color="green">{{ $t('weather.status.sky') }}:
            {{ state?.sky ?? '-' }}</a-tag>
          <a-tag color="lime">{{ $t('weather.nightLevel') }}:
            {{ state?.nightLevel == null ? '-' : Math.round(state.nightLevel * 100) + '%' }}</a-tag>
          <a-typography-text code v-if="state?.equivalentCommand">
            {{ state.equivalentCommand }}</a-typography-text>
          <a-tag color="orange">{{ $t('weather.status.season') }}:
            {{ state?.season ? $t(`weather.season.${state.season}`) : '-'
            }}</a-tag>
          <a-tag v-if="state?.skyOverridden" color="red">
            {{ $t('weather.status.skyOverridden') }}
          </a-tag>
          <a-tag v-if="state?.timeOverridden" color="purple">
            {{ $t('weather.status.timeOverridden') }}
          </a-tag>
          <a-tag v-if="state?.bareSky" color="gray">
            {{ $t('weather.status.bareSky') }}
          </a-tag>
        </a-space>
        <a-space>
          <a-button :loading="stateLoading" @click="refreshState">
            {{ $t('weather.button.refreshState') }}
          </a-button>
          <a-button type="primary" status="warning" :loading="reloading" @click="reloadClick">
            {{ $t('weather.button.reload') }}
          </a-button>
        </a-space>
      </div>

      <a-tabs
        lazy-load
        type="card-gutter"
        :default-active-key="'quick'"
        @change="tabChange"
      >
        <a-tab-pane key="climate" title="气候总览 V2">
          <weather-climate-tab v-if="visited.climate" />
        </a-tab-pane>
        <a-tab-pane key="quick" :title="$t('weather.tab.quick')">
          <weather-quick-tab v-if="visited.quick" @refresh-state="refreshState" />
        </a-tab-pane>
        <a-tab-pane key="region" :title="$t('weather.tab.region')">
          <weather-region-tab v-if="visited.region" />
        </a-tab-pane>
        <a-tab-pane key="seasonWeight" :title="$t('weather.tab.seasonWeight')">
          <weather-season-weight-tab v-if="visited.seasonWeight" />
        </a-tab-pane>
        <a-tab-pane key="mapRegion" :title="$t('weather.tab.mapRegion')">
          <weather-map-region-tab v-if="visited.mapRegion" />
        </a-tab-pane>
        <a-tab-pane key="override" :title="$t('weather.tab.override')">
          <weather-override-tab v-if="visited.override" :state="state" @refresh-state="refreshState" />
        </a-tab-pane>
        <a-tab-pane key="timing" :title="$t('weather.tab.timing')">
          <weather-timing-tab v-if="visited.timing" />
        </a-tab-pane>
        <a-tab-pane key="intensity" :title="$t('weather.tab.intensity')">
          <weather-intensity-tab v-if="visited.intensity" />
        </a-tab-pane>
        <a-tab-pane key="element" title="现象强度 / 元素规则">
          <weather-element-tab v-if="visited.element" />
        </a-tab-pane>
      </a-tabs>
    </a-card>
  </div>
</template>

<script lang="ts" setup>
  import { reactive, ref, onMounted, onUnmounted } from 'vue';
  import { Message } from '@arco-design/web-vue';
  import { useI18n } from 'vue-i18n';
  import { getWeatherState, reloadWeather, WeatherStateResult } from '@/api/weather';
  import WeatherQuickTab from './quickTab.vue';
  import WeatherRegionTab from './regionTab.vue';
  import WeatherSeasonWeightTab from './seasonWeightTab.vue';
  import WeatherMapRegionTab from './mapRegionTab.vue';
  import WeatherOverrideTab from './overrideTab.vue';
  import WeatherTimingTab from './timingTab.vue';
  import WeatherIntensityTab from './intensityTab.vue';
  import WeatherClimateTab from './climateTab.vue';
  import WeatherElementTab from './elementTab.vue';

  const { t } = useI18n();
  const state = ref<WeatherStateResult | null>(null);
  const stateLoading = ref(false);
  const reloading = ref(false);

  // lazy-load + 访问过才保持挂载（切回不重复请求首屏由子组件自行处理）
  const visited = reactive<Record<string, boolean>>({
    climate: false,
    quick: true,
    region: true,
    seasonWeight: false,
    mapRegion: false,
    override: false,
    timing: false,
    intensity: false,
    element: false,
  });
  const tabChange = (key: string | number) => {
    visited[String(key)] = true;
  };

  const refreshState = async () => {
    stateLoading.value = true;
    try {
      const { data } = await getWeatherState();
      state.value = data;
    } finally {
      stateLoading.value = false;
    }
  };

  const reloadClick = async () => {
    reloading.value = true;
    try {
      await reloadWeather();
      Message.success(t('weather.message.reloadSuccess'));
      await refreshState();
    } finally {
      reloading.value = false;
    }
  };

  // 状态条 10s 轮询（override 倒计时等以子组件自身的 1s tick 处理）
  let timer: number | undefined;
  onMounted(() => {
    refreshState();
    timer = window.setInterval(refreshState, 10000);
  });
  onUnmounted(() => {
    if (timer !== undefined) window.clearInterval(timer);
  });
</script>

<script lang="ts">
  export default {
    name: 'Weather',
  };
</script>

<style scoped lang="less">
  .status-bar {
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
</style>
