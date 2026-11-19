<template>
  <div>
    <a-space style="margin-bottom: 16px" wrap>
      <a-input
        v-model="filter"
        style="width: 220px"
        :placeholder="$t('weather.placeholder.filterSeasonWeight')"
        allow-clear
      >
        <template #prefix><icon-search /></template>
      </a-input>
      <a-button type="primary" @click="openAdd">
        <template #icon><icon-plus /></template>
        {{ $t('button.add') }}
      </a-button>
      <a-button :loading="loading" @click="loadData">
        {{ $t('button.reset') }}
      </a-button>
    </a-space>

    <a-table
      row-key="id"
      :loading="loading"
      :data="filteredList"
      :pagination="{ pageSize: 20, showTotal: true }"
      :bordered="{ cell: true }"
    >
      <template #columns>
        <a-table-column :title="$t('weather.seasonWeight.column.id')" data-index="id" :width="70" align="center" />
        <a-table-column :title="$t('weather.seasonWeight.column.season')" :width="120" align="center">
          <template #cell="{ record }">
            <a-tag color="arcoblue">{{ $t(`weather.season.${record.season}`) }}</a-tag>
          </template>
        </a-table-column>
        <a-table-column :title="$t('weather.seasonWeight.column.profileId')" :width="150" align="center">
          <template #cell="{ record }">
            <a-tag color="green">{{ profileNameById(record.profileId) }}</a-tag>
          </template>
        </a-table-column>
        <a-table-column :title="$t('weather.seasonWeight.column.weight')" data-index="weight" :width="100" align="center" />
        <a-table-column :title="$t('weather.column.operate')" :width="140" align="center" fixed="right">
          <template #cell="{ record }">
            <a-button type="text" size="mini" @click="openEdit(record)">
              {{ $t('button.edit') }}
            </a-button>
            <a-popconfirm
              :content="$t('weather.confirm.delete')"
              position="left"
              @ok="() => deleteClick(record)"
            >
              <a-button type="text" size="mini" status="danger">
                {{ $t('button.delete') }}
              </a-button>
            </a-popconfirm>
          </template>
        </a-table-column>
      </template>
    </a-table>

    <a-modal
      v-model:visible="visible"
      :title="form.id ? $t('weather.seasonWeight.editTitle') : $t('weather.seasonWeight.addTitle')"
      :width="520"
      draggable
      :ok-loading="saving"
      :ok-text="$t('button.submit')"
      :on-before-ok="saveClick"
    >
      <a-form :model="form" :auto-label-width="true">
        <a-form-item :label="$t('weather.seasonWeight.column.season')" :required="true">
          <a-select v-model="form.season" allow-search>
            <a-option v-for="s in WEATHER_SEASONS" :key="s" :value="s">
              {{ $t(`weather.season.${s}`) }} ({{ s }})
            </a-option>
          </a-select>
        </a-form-item>
        <a-form-item :label="$t('weather.seasonWeight.column.profileId')" :required="true">
          <a-select v-model="form.profileId" allow-search>
            <a-option v-for="p in WEATHER_PROFILES" :key="p.id" :value="p.id">
              {{ p.id }} · {{ p.name }}
            </a-option>
          </a-select>
        </a-form-item>
        <a-form-item :label="$t('weather.seasonWeight.column.weight')" :required="true">
          <a-input-number
            v-model="form.weight"
            :min="0"
            :precision="3"
            style="width: 100%"
          />
        </a-form-item>
      </a-form>
    </a-modal>
  </div>
</template>

<script lang="ts" setup>
  import { computed, reactive, ref, onMounted } from 'vue';
  import { Message } from '@arco-design/web-vue';
  import { useI18n } from 'vue-i18n';
  import {
    deleteSeasonWeight,
    getSeasonWeightList,
    saveSeasonWeight,
    WeatherSeasonWeightRecord,
  } from '@/api/weather';
  import {
    WEATHER_PROFILES,
    WEATHER_SEASONS,
    profileNameById,
  } from './constants';

  const { t } = useI18n();
  const loading = ref(false);
  const saving = ref(false);
  const visible = ref(false);
  const filter = ref('');
  const list = ref<WeatherSeasonWeightRecord[]>([]);

  const filteredList = computed(() => {
    const kw = filter.value.trim().toLowerCase();
    if (!kw) return list.value;
    return list.value.filter(
      (r) =>
        r.season.toLowerCase().includes(kw) ||
        t(`weather.season.${r.season}`).toLowerCase().includes(kw) ||
        profileNameById(r.profileId).toLowerCase().includes(kw)
    );
  });

  const loadData = async () => {
    loading.value = true;
    try {
      const { data } = await getSeasonWeightList();
      list.value = data;
    } finally {
      loading.value = false;
    }
  };

  // ---- 表单 ----
  const emptyForm = (): WeatherSeasonWeightRecord => ({
    season: 'SPRING',
    profileId: 0,
    weight: 1,
  });
  const form = reactive<WeatherSeasonWeightRecord>(emptyForm());

  const resetForm = (record?: WeatherSeasonWeightRecord) => {
    Object.assign(form, emptyForm(), record || {});
  };

  const openAdd = () => {
    delete form.id;
    resetForm();
    visible.value = true;
  };
  const openEdit = (record: WeatherSeasonWeightRecord) => {
    resetForm(record);
    visible.value = true;
  };

  const saveClick = async (done: (ok: boolean) => void) => {
    if (!form.season) {
      Message.warning(t('weather.message.seasonRequired'));
      done(false);
      return;
    }
    if (form.profileId == null) {
      Message.warning(t('weather.message.profileRequired'));
      done(false);
      return;
    }
    if (form.weight == null || !Number.isFinite(Number(form.weight))) {
      Message.warning(t('weather.message.weightInvalid'));
      done(false);
      return;
    }
    saving.value = true;
    try {
      await saveSeasonWeight({ ...form });
      Message.success(form.id ? t('weather.message.updated') : t('weather.message.created'));
      visible.value = false;
      await loadData();
      done(true);
    } catch {
      done(false);
    } finally {
      saving.value = false;
    }
  };

  const deleteClick = async (record: WeatherSeasonWeightRecord) => {
    if (record.id == null) return;
    await deleteSeasonWeight(record.id);
    Message.success(t('weather.message.deleted'));
    await loadData();
  };

  onMounted(loadData);
</script>

<script lang="ts">
  export default { name: 'WeatherSeasonWeightTab' };
</script>
