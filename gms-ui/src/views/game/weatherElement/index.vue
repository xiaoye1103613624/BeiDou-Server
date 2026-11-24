<template>
  <div class="container">
    <Breadcrumb />
    <a-card class="general-card" :title="$t('weatherElement.title')">
      <div class="state-bar">
        <a-alert type="info" style="flex: 1">
          {{ $t('weatherElement.hint') }}
        </a-alert>
        <a-space>
          <a-button :loading="loading" @click="loadData">{{ $t('weather.button.refreshState') }}</a-button>
          <a-button type="primary" status="warning" :loading="reloading" @click="reloadClick">
            {{ $t('weather.button.reload') }}
          </a-button>
          <a-button type="primary" @click="openAdd">
            <template #icon><icon-plus /></template>
            {{ $t('weatherElement.add') }}
          </a-button>
        </a-space>
      </div>

      <a-table row-key="id" :loading="loading" :data="list" :pagination="{ pageSize: 20, showTotal: true }" :bordered="{ cell: true }">
        <template #columns>
          <a-table-column :title="$t('weatherElement.col.id')" data-index="id" :width="70" align="center" />
          <a-table-column :title="$t('weatherElement.col.sky')" :width="110" align="center">
            <template #cell="{ record }">{{ skyLabel(record.skyId) }}</template>
          </a-table-column>
          <a-table-column :title="$t('weatherElement.col.element')" :width="100" align="center">
            <template #cell="{ record }">{{ elementLabel(record.element) }}</template>
          </a-table-column>
          <a-table-column :title="$t('weatherElement.col.scope')" :width="130" align="center">
            <template #cell="{ record }">{{ scopeLabel(record.scope) }}</template>
          </a-table-column>
          <a-table-column :title="$t('weatherElement.col.multiplier')" data-index="multiplier" :width="100" align="center" />
          <a-table-column :title="$t('weather.enabled.yes')" :width="90" align="center">
            <template #cell="{ record }">
              <a-tag :color="record.enabled === 1 ? 'green' : 'gray'">
                {{ record.enabled === 1 ? $t('weather.enabled.yes') : $t('weather.enabled.no') }}
              </a-tag>
            </template>
          </a-table-column>
          <a-table-column :title="$t('weather.column.remark')" data-index="remark" ellipsis tooltip />
          <a-table-column :title="$t('weather.column.operate')" :width="140" align="center">
            <template #cell="{ record }">
              <a-space>
                <a-link @click="openEdit(record)">{{ $t('button.edit') }}</a-link>
                <a-popconfirm :content="$t('weather.confirm.delete')" @ok="deleteClick(record.id)">
                  <a-link status="danger">{{ $t('button.delete') }}</a-link>
                </a-popconfirm>
              </a-space>
            </template>
          </a-table-column>
        </template>
      </a-table>
    </a-card>

    <a-modal
      v-model:visible="visible"
      :title="editing ? $t('weatherElement.edit') : $t('weatherElement.add')"
      :width="480"
      :ok-loading="saving"
      :on-before-ok="saveClick"
    >
      <a-form :model="form" :auto-label-width="true">
        <a-form-item :label="$t('weatherElement.col.sky')">
          <a-select v-model="form.skyId">
            <a-option v-for="s in SKIES" :key="s.id" :value="s.id">{{ s.label }}</a-option>
          </a-select>
        </a-form-item>
        <a-form-item :label="$t('weatherElement.col.element')">
          <a-select v-model="form.element">
            <a-option v-for="e in ELEMENTS" :key="e.id" :value="e.id">{{ e.label }}</a-option>
          </a-select>
        </a-form-item>
        <a-form-item :label="$t('weatherElement.col.scope')">
          <a-select v-model="form.scope">
            <a-option v-for="s in SCOPES" :key="s.id" :value="s.id">{{ $t(s.i18n) }}</a-option>
          </a-select>
        </a-form-item>
        <a-form-item :label="$t('weatherElement.col.multiplier')">
          <a-input-number v-model="form.multiplier" :min="0.5" :max="2" :step="0.05" :precision="2" style="width: 100%" />
        </a-form-item>
        <a-form-item :label="$t('weather.enabled.yes')">
          <a-switch v-model="enabledInput" type="round" />
        </a-form-item>
        <a-form-item :label="$t('weather.column.remark')">
          <a-input v-model="form.remark" />
        </a-form-item>
      </a-form>
    </a-modal>
  </div>
</template>

<script lang="ts" setup>
  import { onMounted, reactive, ref } from 'vue';
  import { Message } from '@arco-design/web-vue';
  import { useI18n } from 'vue-i18n';
  import {
    deleteWeatherElementRule,
    listWeatherElementRules,
    reloadWeatherElementRules,
    saveWeatherElementRule,
    WeatherElementRule,
  } from '@/api/weatherElement';

  const { t } = useI18n();
  const loading = ref(false);
  const reloading = ref(false);
  const saving = ref(false);
  const visible = ref(false);
  const editing = ref(false);
  const list = ref<WeatherElementRule[]>([]);
  const enabledInput = ref(true);

  const SKIES = [
    { id: 0, label: 'CLEAR' }, { id: 1, label: 'RAIN' }, { id: 2, label: 'SNOW' },
    { id: 3, label: 'OVERCAST' }, { id: 4, label: 'STORM' }, { id: 5, label: 'BLIZZARD' },
    { id: 6, label: 'LEAVES' }, { id: 7, label: 'BLOSSOM' }, { id: 8, label: 'SANDSTORM' },
    { id: 9, label: 'NIGHT' },
  ];
  const ELEMENTS = [
    { id: 0, label: 'NEUTRAL' }, { id: 2, label: 'FIRE' }, { id: 3, label: 'ICE' },
    { id: 4, label: 'LIGHTING' }, { id: 5, label: 'POISON' }, { id: 6, label: 'HOLY' },
    { id: 7, label: 'DARKNESS' },
  ];
  const SCOPES = [
    { id: 0, i18n: 'weatherElement.scope.skill' },
    { id: 1, i18n: 'weatherElement.scope.monsterIn' },
    { id: 2, i18n: 'weatherElement.scope.monsterOut' },
  ];

  const form = reactive<WeatherElementRule>({
    skyId: 0, element: 2, scope: 0, multiplier: 1, remark: '',
  });

  const skyLabel = (id: number) => SKIES.find((s) => s.id === id)?.label ?? `#${id}`;
  const elementLabel = (id: number) => ELEMENTS.find((e) => e.id === id)?.label ?? `#${id}`;
  const scopeLabel = (id: number) => {
    const s = SCOPES.find((x) => x.id === id);
    return s ? t(s.i18n) : `#${id}`;
  };

  const loadData = async () => {
    loading.value = true;
    try {
      const { data } = await listWeatherElementRules();
      list.value = data;
    } finally {
      loading.value = false;
    }
  };

  const openAdd = () => {
    editing.value = false;
    Object.assign(form, { skyId: 0, element: 2, scope: 0, multiplier: 1, remark: '' });
    delete form.id;
    enabledInput.value = true;
    visible.value = true;
  };
  const openEdit = (record: WeatherElementRule) => {
    editing.value = true;
    Object.assign(form, record);
    enabledInput.value = record.enabled !== 0;
    visible.value = true;
  };

  const saveClick = async (done: (ok: boolean) => void) => {
    saving.value = true;
    try {
      await saveWeatherElementRule({ ...form, enabled: enabledInput.value ? 1 : 0 });
      Message.success(t('weather.message.updated'));
      visible.value = false;
      await loadData();
      done(true);
    } catch {
      done(false);
    } finally {
      saving.value = false;
    }
  };

  const deleteClick = async (id?: number) => {
    if (id == null) return;
    await deleteWeatherElementRule(id);
    Message.success(t('weather.message.deleted'));
    await loadData();
  };

  const reloadClick = async () => {
    reloading.value = true;
    try {
      await reloadWeatherElementRules();
      Message.success(t('weather.message.reloadSuccess'));
    } finally {
      reloading.value = false;
    }
  };

  onMounted(loadData);
</script>

<script lang="ts">
  export default { name: 'WeatherElement' };
</script>

<style scoped lang="less">
  .state-bar {
    display: flex;
    justify-content: space-between;
    align-items: flex-start;
    flex-wrap: wrap;
    gap: 12px;
    margin-bottom: 16px;
  }
</style>
