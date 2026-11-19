<template>
  <div>
    <a-space style="margin-bottom: 16px" wrap>
      <a-input
        v-model="filter"
        style="width: 220px"
        :placeholder="$t('weather.placeholder.filterMapRegion')"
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
        <a-table-column :title="$t('weather.mapRegion.column.id')" data-index="id" :width="70" align="center" />
        <a-table-column :title="$t('weather.mapRegion.column.mapId')" data-index="mapId" :width="100" align="center" />
        <a-table-column :title="$t('weather.mapRegion.column.regionName')" :width="180" align="center">
          <template #cell="{ record }">
            <a-tag color="arcoblue">{{ record.regionName }}</a-tag>
          </template>
        </a-table-column>
        <a-table-column :title="$t('weather.column.remark')" data-index="remark" ellipsis tooltip :width="140" />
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
      :title="form.id ? $t('weather.mapRegion.editTitle') : $t('weather.mapRegion.addTitle')"
      :width="520"
      draggable
      :ok-loading="saving"
      :ok-text="$t('button.submit')"
      :on-before-ok="saveClick"
    >
      <a-form :model="form" :auto-label-width="true">
        <a-form-item :label="$t('weather.mapRegion.column.mapId')" :required="true">
          <a-input-number v-model="form.mapId" :min="0" style="width: 100%" />
        </a-form-item>
        <a-form-item :label="$t('weather.mapRegion.column.regionName')" :required="true">
          <a-select v-model="form.regionName" allow-search>
            <a-option v-for="r in WEATHER_REGIONS" :key="r" :value="r">{{ r }}</a-option>
          </a-select>
        </a-form-item>
        <a-form-item :label="$t('weather.column.remark')">
          <a-input v-model="form.remark" />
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
    deleteMapRegion,
    getMapRegionList,
    saveMapRegion,
    WeatherMapRegionRecord,
  } from '@/api/weather';
  import { WEATHER_REGIONS } from './constants';

  const { t } = useI18n();
  const loading = ref(false);
  const saving = ref(false);
  const visible = ref(false);
  const filter = ref('');
  const list = ref<WeatherMapRegionRecord[]>([]);

  const filteredList = computed(() => {
    const kw = filter.value.trim().toLowerCase();
    if (!kw) return list.value;
    return list.value.filter(
      (r) =>
        r.regionName.toLowerCase().includes(kw) ||
        String(r.mapId).includes(kw) ||
        (r.remark || '').toLowerCase().includes(kw)
    );
  });

  const loadData = async () => {
    loading.value = true;
    try {
      const { data } = await getMapRegionList();
      list.value = data;
    } finally {
      loading.value = false;
    }
  };

  // ---- 表单 ----
  const emptyForm = (): WeatherMapRegionRecord => ({
    mapId: 0,
    regionName: 'DEFAULT',
    remark: '',
  });
  const form = reactive<WeatherMapRegionRecord>(emptyForm());

  const resetForm = (record?: WeatherMapRegionRecord) => {
    Object.assign(form, emptyForm(), record || {});
  };

  const openAdd = () => {
    delete form.id;
    resetForm();
    visible.value = true;
  };
  const openEdit = (record: WeatherMapRegionRecord) => {
    resetForm(record);
    visible.value = true;
  };

  const saveClick = async (done: (ok: boolean) => void) => {
    if (form.mapId == null || !Number.isFinite(Number(form.mapId))) {
      Message.warning(t('weather.message.mapIdInvalid'));
      done(false);
      return;
    }
    if (!form.regionName) {
      Message.warning(t('weather.message.regionNameRequired'));
      done(false);
      return;
    }
    saving.value = true;
    try {
      await saveMapRegion({ ...form });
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

  const deleteClick = async (record: WeatherMapRegionRecord) => {
    if (record.id == null) return;
    await deleteMapRegion(record.id);
    Message.success(t('weather.message.deleted'));
    await loadData();
  };

  onMounted(loadData);
</script>

<script lang="ts">
  export default { name: 'WeatherMapRegionTab' };
</script>
