<template>
  <div>
    <a-space style="margin-bottom: 16px" wrap>
      <a-input
        v-model="filter"
        style="width: 220px"
        :placeholder="$t('weather.placeholder.filterRegion')"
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
        <a-table-column :title="$t('weather.region.column.id')" data-index="id" :width="70" align="center" />
        <a-table-column :title="$t('weather.region.column.regionName')" data-index="regionName" :width="160" align="center">
          <template #cell="{ record }">
            <a-tag color="arcoblue">{{ record.regionName }}</a-tag>
          </template>
        </a-table-column>
        <a-table-column :title="$t('weather.region.column.forcedProfile')" :width="130" align="center">
          <template #cell="{ record }">
            <a-tag v-if="record.forcedProfile != null" color="green">
              {{ profileNameById(record.forcedProfile) }}
            </a-tag>
            <span v-else>{{ $t('weather.region.rollRandom') }}</span>
          </template>
        </a-table-column>
        <a-table-column :title="$t('weather.region.column.tintRgb')" :width="120" align="center">
          <template #cell="{ record }">
            <span v-if="record.tintRgb != null">
              <span class="tint-swatch" :style="{ background: tintCss(record.tintRgb) }" />
              {{ tintHex(record.tintRgb) }}
            </span>
            <span v-else>-</span>
          </template>
        </a-table-column>
        <a-table-column :title="$t('weather.region.column.biasCsv')" data-index="biasCsv" ellipsis tooltip />
        <a-table-column :title="$t('weather.region.column.enabled')" :width="90" align="center">
          <template #cell="{ record }">
            <a-tag :color="record.enabled === 1 ? 'green' : 'red'">
              {{ record.enabled === 1 ? $t('weather.enabled.yes') : $t('weather.enabled.no') }}
            </a-tag>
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
      :title="form.id ? $t('weather.region.editTitle') : $t('weather.region.addTitle')"
      :width="520"
      draggable
      :ok-loading="saving"
      :ok-text="$t('button.submit')"
      :on-before-ok="saveClick"
    >
      <a-form :model="form" :auto-label-width="true">
        <a-form-item :label="$t('weather.region.column.regionName')" :required="true">
          <a-select v-model="form.regionName" allow-search>
            <a-option v-for="r in WEATHER_REGIONS" :key="r" :value="r">{{ r }}</a-option>
          </a-select>
        </a-form-item>
        <a-form-item :label="$t('weather.region.column.forcedProfile')">
          <a-select v-model="forcedProfileSelect" allow-clear :placeholder="$t('weather.region.rollRandom')">
            <a-option v-for="p in WEATHER_PROFILES" :key="p.id" :value="p.id">
              {{ p.id }} · {{ p.name }}
            </a-option>
          </a-select>
        </a-form-item>
        <a-form-item :label="$t('weather.region.column.tintRgb')">
          <a-input v-model="tintHexInput" placeholder="0x4A5A8C / 4A5A8C">
            <template #suffix>
              <span class="tint-swatch" :style="{ background: tintInputCss }" />
            </template>
          </a-input>
        </a-form-item>
        <a-form-item :label="$t('weather.region.column.biasCsv')">
          <a-input v-model="form.biasCsv" placeholder="1.0,1.0,1.0,1.0,1.0,1.0,1.0,0.0,0.0" />
          <template #extra>{{ $t('weather.region.biasHint') }}</template>
        </a-form-item>
        <a-form-item :label="$t('weather.region.column.enabled')">
          <a-switch v-model="form.enabled" type="round" :checked-value="1" :unchecked-value="0" />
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
    deleteRegion,
    getRegionList,
    saveRegion,
    WeatherRegionRecord,
  } from '@/api/weather';
  import {
    WEATHER_PROFILES,
    WEATHER_REGIONS,
    profileNameById,
  } from './constants';

  const { t } = useI18n();
  const loading = ref(false);
  const saving = ref(false);
  const visible = ref(false);
  const filter = ref('');
  const list = ref<WeatherRegionRecord[]>([]);

  const filteredList = computed(() => {
    const kw = filter.value.trim().toLowerCase();
    if (!kw) return list.value;
    return list.value.filter(
      (r) =>
        r.regionName.toLowerCase().includes(kw) ||
        (r.remark || '').toLowerCase().includes(kw)
    );
  });

  const loadData = async () => {
    loading.value = true;
    try {
      const { data } = await getRegionList();
      list.value = data;
    } finally {
      loading.value = false;
    }
  };

  const tintHex = (v: number) => `#${v.toString(16).padStart(6, '0').toUpperCase()}`;
  const tintCss = (v: number | null | undefined) => (v == null ? 'transparent' : tintHex(v));

  // ---- 表单 ----
  const emptyForm = (): WeatherRegionRecord => ({
    regionName: 'DEFAULT',
    forcedProfile: null,
    tintRgb: null,
    biasCsv: '',
    enabled: 1,
    remark: '',
  });
  const form = reactive<WeatherRegionRecord>(emptyForm());
  // a-select allow-clear 会产出 undefined，单独用 ref 承载再映射回可为 null 的字段
  const forcedProfileSelect = ref<number | undefined>(undefined);

  /** tintRgb（整数）用十六进制文本编辑，转换集中在这里。 */
  const tintHexInput = ref('');
  const parseTint = (hex: string): number | null => {
    const m = /^(?:0x)?([0-9a-fA-F]{6})$/.exec(hex.trim());
    return m ? parseInt(m[1], 16) : null;
  };
  const tintInputCss = computed(() => {
    const v = parseTint(tintHexInput.value);
    return v == null ? 'transparent' : tintHex(v);
  });

  const resetForm = (record?: WeatherRegionRecord) => {
    Object.assign(form, emptyForm(), record || {});
    forcedProfileSelect.value = form.forcedProfile ?? undefined;
    tintHexInput.value = form.tintRgb != null ? tintHex(form.tintRgb) : '';
  };

  const openAdd = () => {
    delete form.id;
    resetForm();
    visible.value = true;
  };
  const openEdit = (record: WeatherRegionRecord) => {
    resetForm(record);
    visible.value = true;
  };

  const saveClick = async (done: (ok: boolean) => void) => {
    if (!form.regionName) {
      Message.warning(t('weather.message.regionNameRequired'));
      done(false);
      return;
    }
    if (tintHexInput.value.trim()) {
      const v = parseTint(tintHexInput.value);
      if (v == null) {
        Message.warning(t('weather.message.tintInvalid'));
        done(false);
        return;
      }
      form.tintRgb = v;
    } else {
      form.tintRgb = null;
    }
    if (form.biasCsv && form.biasCsv.trim()) {
      const parts = form.biasCsv.split(',').map((s) => s.trim());
      if (parts.length !== 9 || parts.some((s) => !Number.isFinite(Number(s)))) {
        Message.warning(t('weather.message.biasInvalid'));
        done(false);
        return;
      }
      form.biasCsv = parts.join(',');
    }
    form.forcedProfile = forcedProfileSelect.value ?? null;
    saving.value = true;
    try {
      await saveRegion({ ...form });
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

  const deleteClick = async (record: WeatherRegionRecord) => {
    if (record.id == null) return;
    await deleteRegion(record.id);
    Message.success(t('weather.message.deleted'));
    await loadData();
  };

  onMounted(loadData);
</script>

<script lang="ts">
  export default { name: 'WeatherRegionTab' };
</script>

<style scoped lang="less">
  .tint-swatch {
    display: inline-block;
    width: 12px;
    height: 12px;
    border: 1px solid var(--color-border-2);
    border-radius: 2px;
    vertical-align: middle;
    margin-right: 4px;
  }
</style>
