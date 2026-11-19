<template>
  <div>
    <!-- current state + remaining countdown -->
    <div class="state-bar">
      <a-space wrap :size="12">
        <a-tag color="arcoblue">{{ $t('weather.status.clock') }}: {{ props.state?.clock ?? '-' }}</a-tag>
        <a-tag color="green">{{ $t('weather.status.sky') }}: {{ props.state?.sky ?? '-' }}</a-tag>
        <a-tag color="orange">
          {{ $t('weather.status.season') }}:
          {{ props.state?.season ? $t(`weather.season.${props.state.season}`) : '-' }}
        </a-tag>
        <a-tag v-if="props.state?.skyOverridden" color="red">
          {{ $t('weather.status.skyOverridden') }}
        </a-tag>
        <a-tag v-if="props.state?.timeOverridden" color="purple">
          {{ $t('weather.status.timeOverridden') }}
        </a-tag>
        <a-tag v-if="props.state?.bareSky" color="gray">
          {{ $t('weather.status.bareSky') }}
        </a-tag>
        <a-tag color="cyan">
          {{ $t('weather.override.remaining') }}: {{ remainingText }}
        </a-tag>
      </a-space>
      <a-space>
        <a-button :loading="listLoading" @click="loadData">
          {{ $t('button.reset') }}
        </a-button>
        <a-button @click="emit('refresh-state')">
          {{ $t('weather.button.refreshState') }}
        </a-button>
      </a-space>
    </div>

    <a-space style="margin-bottom: 16px" wrap>
      <a-button type="primary" @click="openAdd">
        <template #icon><icon-plus /></template>
        {{ $t('weather.override.set') }}
      </a-button>
      <a-popconfirm
        :content="$t('weather.override.confirmClear')"
        position="top"
        @ok="clearClick"
      >
        <a-button type="primary" status="danger">
          <template #icon><icon-delete /></template>
          {{ $t('weather.override.clearAll') }}
        </a-button>
      </a-popconfirm>
    </a-space>

    <a-table
      row-key="id"
      :loading="listLoading"
      :data="list"
      :pagination="{ pageSize: 20, showTotal: true }"
      :bordered="{ cell: true }"
    >
      <template #columns>
        <a-table-column :title="$t('weather.override.column.id')" data-index="id" :width="70" align="center" />
        <a-table-column :title="$t('weather.override.column.scope')" data-index="scope" :width="110" align="center" />
        <a-table-column :title="$t('weather.override.column.profileId')" :width="130" align="center">
          <template #cell="{ record }">
            <a-tag v-if="record.profileId != null" color="green">
              {{ profileNameById(record.profileId) }}
            </a-tag>
            <span v-else>-</span>
          </template>
        </a-table-column>
        <a-table-column :title="$t('weather.override.column.timeMinute')" :width="110" align="center">
          <template #cell="{ record }">
            {{ minuteToClock(record.timeMinute) }}
          </template>
        </a-table-column>
        <a-table-column :title="$t('weather.override.column.bareSky')" :width="100" align="center">
          <template #cell="{ record }">
            <a-tag :color="record.bareSky === 1 ? 'gray' : 'green'">
              {{ record.bareSky === 1
                ? $t('weather.override.bareSky.true')
                : $t('weather.override.bareSky.false') }}
            </a-tag>
          </template>
        </a-table-column>
        <a-table-column :title="$t('weather.override.column.expireAt')" :width="170" align="center">
          <template #cell="{ record }">
            {{ record.expireAt ? new Date(record.expireAt).toLocaleString() : '-' }}
          </template>
        </a-table-column>
        <a-table-column :title="$t('weather.column.remark')" data-index="remark" ellipsis tooltip :width="140" />
      </template>
    </a-table>

    <a-modal
      v-model:visible="visible"
      :title="$t('weather.override.set')"
      :width="520"
      draggable
      :ok-loading="saving"
      :ok-text="$t('button.submit')"
      :on-before-ok="saveClick"
    >
      <a-form :model="form" :auto-label-width="true">
        <a-form-item :label="$t('weather.override.column.profileId')">
          <a-select v-model="profileSelect" allow-clear :placeholder="$t('weather.override.noChange')">
            <a-option v-for="p in WEATHER_PROFILES" :key="p.id" :value="p.id">
              {{ p.id }} · {{ p.name }}
            </a-option>
          </a-select>
        </a-form-item>
        <a-form-item :label="$t('weather.override.column.timeMinute')">
          <a-input
            v-model="timeInput"
            :placeholder="$t('weather.override.timePlaceholder')"
            allow-clear
          />
          <template #extra>{{ $t('weather.override.timeHint') }}</template>
        </a-form-item>
        <a-form-item :label="$t('weather.override.quickTime')">
          <a-space wrap>
            <a-button
              v-for="q in QUICK_TIMES"
              :key="q.key"
              size="mini"
              :type="timeInput === minuteToClock(q.minute) ? 'primary' : 'outline'"
              @click="timeInput = minuteToClock(q.minute)"
            >
              {{ $t(`weather.override.quick.${q.key}`) }}
            </a-button>
          </a-space>
        </a-form-item>
        <a-form-item :label="$t('weather.override.column.bareSky')">
          <a-switch v-model="bareSkyInput" type="round" />
        </a-form-item>
        <a-form-item :label="$t('weather.override.column.holdMs')">
          <a-input-number
            v-model="form.holdMs"
            :min="1000"
            :step="60000"
            style="width: 100%"
          />
          <template #extra>{{ $t('weather.override.holdHint') }}</template>
        </a-form-item>
        <a-form-item :label="$t('weather.column.remark')">
          <a-input v-model="form.remark" />
        </a-form-item>
      </a-form>
    </a-modal>
  </div>
</template>

<script lang="ts" setup>
  import { computed, reactive, ref, onMounted, onUnmounted } from 'vue';
  import { Message } from '@arco-design/web-vue';
  import { useI18n } from 'vue-i18n';
  import {
    clearOverride,
    getOverrideList,
    setOverride,
    WeatherOverrideRecord,
    WeatherOverrideSetParams,
    WeatherStateResult,
  } from '@/api/weather';
  import {
    QUICK_TIMES,
    WEATHER_PROFILES,
    clockToMinute,
    formatCountdown,
    minuteToClock,
    profileNameById,
  } from './constants';

  const props = defineProps<{ state: WeatherStateResult | null }>();
  const emit = defineEmits<{ (e: 'refresh-state'): void }>();

  const { t } = useI18n();
  const listLoading = ref(false);
  const saving = ref(false);
  const visible = ref(false);
  const list = ref<WeatherOverrideRecord[]>([]);

  // 本地 1s tick 倒计时，基于父组件传来的 overrideRemainingSecs 快照
  const tick = ref(0);
  let timer: number | undefined;
  const remainingText = computed(() => {
    // 依赖 tick 触发重算
    void tick.value;
    const secs = props.state?.overrideRemainingSecs ?? 0;
    return secs > 0 ? formatCountdown(Math.max(0, secs - tick.value)) : '-';
  });
  onMounted(() => {
    timer = window.setInterval(() => {
      tick.value += 1;
    }, 1000);
  });
  onUnmounted(() => {
    if (timer !== undefined) window.clearInterval(timer);
  });

  const loadData = async () => {
    listLoading.value = true;
    try {
      const { data } = await getOverrideList();
      list.value = data;
    } finally {
      listLoading.value = false;
    }
  };

  // ---- 表单 ----
  const emptyForm = (): WeatherOverrideSetParams => ({
    profileId: null,
    timeMinute: null,
    bareSky: false,
    holdMs: 3600000,
    remark: '',
  });
  const form = reactive<WeatherOverrideSetParams>(emptyForm());
  const timeInput = ref('');
  const bareSkyInput = ref(false);
  const profileSelect = ref<number | undefined>(undefined);

  const resetForm = () => {
    Object.assign(form, emptyForm());
    timeInput.value = '';
    bareSkyInput.value = false;
    profileSelect.value = undefined;
    tick.value = 0;
  };

  const openAdd = () => {
    resetForm();
    visible.value = true;
  };

  const saveClick = async (done: (ok: boolean) => void) => {
    // HH:MM → minuteOfDay；非法则拒绝
    let timeMinute: number | null = null;
    if (timeInput.value && timeInput.value.trim()) {
      const parsed = clockToMinute(timeInput.value.trim());
      if (parsed == null) {
        Message.warning(t('weather.message.timeInvalid'));
        done(false);
        return;
      }
      timeMinute = parsed;
    }
    if (form.holdMs == null || form.holdMs < 1000) {
      Message.warning(t('weather.message.holdInvalid'));
      done(false);
      return;
    }
    saving.value = true;
    try {
      await setOverride({
        profileId: profileSelect.value ?? null,
        timeMinute,
        bareSky: bareSkyInput.value,
        holdMs: form.holdMs,
        remark: form.remark,
      });
      Message.success(t('weather.message.setSuccess'));
      visible.value = false;
      await loadData();
      emit('refresh-state');
      done(true);
    } catch {
      done(false);
    } finally {
      saving.value = false;
    }
  };

  const clearClick = async () => {
    await clearOverride();
    Message.success(t('weather.message.clearSuccess'));
    await loadData();
    emit('refresh-state');
  };

  onMounted(loadData);
</script>

<script lang="ts">
  export default { name: 'WeatherOverrideTab' };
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
</style>
