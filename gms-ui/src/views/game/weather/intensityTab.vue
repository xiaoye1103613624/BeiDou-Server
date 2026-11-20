<template>
  <div>
    <a-card :title="$t('weather.intensity.title')" style="max-width: 640px">
      <a-form :model="form" :auto-label-width="true">
        <a-form-item
          v-for="row in rows"
          :key="row.key"
          :label="$t(row.i18n)"
        >
          <a-radio-group v-model="form[row.key] as 0 | 1 | 2" type="button">
            <a-radio :value="0">{{ $t('weather.intensity.light') }}</a-radio>
            <a-radio :value="1">{{ $t('weather.intensity.medium') }}</a-radio>
            <a-radio :value="2">{{ $t('weather.intensity.heavy') }}</a-radio>
          </a-radio-group>
        </a-form-item>
        <a-form-item :label="$t('weather.intensity.remark')">
          <a-input v-model="form.remark" allow-clear />
        </a-form-item>
        <a-form-item>
          <a-space>
            <a-button type="primary" :loading="saving" @click="saveClick">
              {{ $t('button.submit') }}
            </a-button>
            <a-button :loading="loading" @click="loadData">
              {{ $t('button.reset') }}
            </a-button>
            <a-popconfirm :content="$t('weather.intensity.resetConfirm')" @ok="resetClick">
              <a-button status="danger">{{ $t('weather.intensity.reset') }}</a-button>
            </a-popconfirm>
          </a-space>
        </a-form-item>
      </a-form>
      <a-alert type="info" :closable="false">
        {{ $t('weather.intensity.hint') }}
      </a-alert>
    </a-card>
  </div>
</template>

<script lang="ts" setup>
  import { reactive, ref, onMounted } from 'vue';
  import { Message } from '@arco-design/web-vue';
  import { useI18n } from 'vue-i18n';
  import {
    getIntensity,
    saveIntensity,
    resetIntensity,
    WeatherIntensityRecord,
  } from '@/api/weather';

  const { t } = useI18n();
  const loading = ref(false);
  const saving = ref(false);

  type Level = 0 | 1 | 2;
  const rows: { key: keyof WeatherIntensityRecord; i18n: string }[] = [
    { key: 'rain_intensity', i18n: 'weather.sky.rain' },
    { key: 'snow_intensity', i18n: 'weather.sky.snow' },
    { key: 'storm_intensity', i18n: 'weather.sky.storm' },
    { key: 'blizzard_intensity', i18n: 'weather.sky.blizzard' },
    { key: 'leaves_intensity', i18n: 'weather.sky.leaves' },
    { key: 'blossom_intensity', i18n: 'weather.sky.blossom' },
    { key: 'sandstorm_intensity', i18n: 'weather.sky.sandstorm' },
    { key: 'overcast_intensity', i18n: 'weather.sky.overcast' },
  ];

  const form = reactive<WeatherIntensityRecord>({
    clear_intensity: 1,
    rain_intensity: 1,
    snow_intensity: 1,
    overcast_intensity: 1,
    storm_intensity: 2,
    blizzard_intensity: 2,
    leaves_intensity: 1,
    blossom_intensity: 1,
    sandstorm_intensity: 2,
    remark: '',
  });

  const loadData = async () => {
    loading.value = true;
    try {
      const res = await getIntensity();
      const data = (res as any)?.data?.data ?? (res as any)?.data ?? res;
      if (data?.config) {
        Object.assign(form, data.config);
      } else {
        const def: Record<string, number> = {
          rain_intensity: 1, snow_intensity: 1, storm_intensity: 2,
          blizzard_intensity: 2, leaves_intensity: 1, blossom_intensity: 1,
          sandstorm_intensity: 2, overcast_intensity: 1, clear_intensity: 1,
        };
        Object.assign(form, def);
      }
    } finally {
      loading.value = false;
    }
  };

  const saveClick = async () => {
    saving.value = true;
    try {
      await saveIntensity({ ...form });
      Message.success(t('weather.intensity.saved'));
      await loadData();
    } finally {
      saving.value = false;
    }
  };

  const resetClick = async () => {
    await resetIntensity();
    Message.success(t('weather.intensity.resetDone'));
    await loadData();
  };

  onMounted(loadData);
</script>
