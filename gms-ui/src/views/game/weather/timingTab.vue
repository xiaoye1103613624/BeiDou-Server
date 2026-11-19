<template>
  <div>
    <a-card :title="$t('weather.timing.title')" style="max-width: 560px">
      <a-form :model="form" :auto-label-width="true">
        <a-form-item :label="$t('weather.timing.dayLength')" :required="true">
          <a-input-number
            v-model="form.day_length_minutes"
            :min="10"
            :max="1440"
            style="width: 100%"
          />
          <template #extra>{{ $t('weather.timing.dayLengthHint') }}</template>
        </a-form-item>
        <a-form-item :label="$t('weather.timing.rollInterval')" :required="true">
          <a-input-number
            v-model="form.roll_interval_minutes"
            :min="1"
            :max="720"
            style="width: 100%"
          />
          <template #extra>{{ $t('weather.timing.rollIntervalHint') }}</template>
        </a-form-item>
        <a-form-item :label="$t('weather.timing.broadcastInterval')" :required="true">
          <a-input-number
            v-model="form.broadcast_interval_seconds"
            :min="10"
            :max="600"
            style="width: 100%"
          />
          <template #extra>{{ $t('weather.timing.broadcastIntervalHint') }}</template>
        </a-form-item>
        <a-form-item>
          <a-space>
            <a-button type="primary" :loading="saving" @click="saveClick">
              {{ $t('button.submit') }}
            </a-button>
            <a-button :loading="loading" @click="loadData">
              {{ $t('button.reset') }}
            </a-button>
          </a-space>
        </a-form-item>
      </a-form>
      <a-alert type="info" :closable="false">
        {{ $t('weather.timing.restartHint') }}
      </a-alert>
    </a-card>
  </div>
</template>

<script lang="ts" setup>
  import { reactive, ref, onMounted } from 'vue';
  import { Message } from '@arco-design/web-vue';
  import { useI18n } from 'vue-i18n';
  import {
    getTiming,
    saveTiming,
    WeatherTimingRecord,
  } from '@/api/weather';

  const { t } = useI18n();
  const loading = ref(false);
  const saving = ref(false);

  const form = reactive<WeatherTimingRecord>({
    day_length_minutes: 720,
    roll_interval_minutes: 30,
    broadcast_interval_seconds: 60,
  });

  const loadData = async () => {
    loading.value = true;
    try {
      const { data } = await getTiming();
      Object.assign(form, data);
    } finally {
      loading.value = false;
    }
  };

  const saveClick = async () => {
    saving.value = true;
    try {
      await saveTiming({ ...form });
      Message.success(t('weather.message.updated'));
      await loadData();
    } finally {
      saving.value = false;
    }
  };

  onMounted(loadData);
</script>

<script lang="ts">
  export default { name: 'WeatherTimingTab' };
</script>
