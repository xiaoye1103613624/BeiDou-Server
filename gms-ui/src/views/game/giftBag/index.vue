<template>
  <div class="container">
    <Breadcrumb />
    <a-card class="general-card" :title="$t('giftbag.title')">
      <a-alert style="margin-bottom:12px" type="info">{{ $t('giftbag.tip') }}</a-alert>
      <a-space style="margin-bottom:12px">
        <a-button type="primary" @click="openCreate">{{ $t('giftbag.add') }}</a-button>
        <a-button @click="load">{{ $t('button.search') }}</a-button>
      </a-space>
      <a-table row-key="id" :loading="loading" :data="rows" :pagination="{ pageSize: 20 }" :bordered="{ cell: true }">
        <template #columns>
          <a-table-column title="ID" data-index="id" :width="70" />
          <a-table-column :title="$t('giftbag.name')" data-index="name" />
          <a-table-column :title="$t('giftbag.mode')" data-index="exchangeMode">
            <template #cell="{ record }">{{ record.exchangeMode === 2 ? $t('giftbag.limited') : $t('giftbag.permanent') }}</template>
          </a-table-column>
          <a-table-column :title="$t('giftbag.price')" data-index="sponsorPrice" />
          <a-table-column :title="$t('giftbag.enabled')" data-index="enabled">
            <template #cell="{ record }">{{ record.enabled === 1 ? $t('giftbag.on') : $t('giftbag.off') }}</template>
          </a-table-column>
          <a-table-column :title="$t('giftbag.remark')" data-index="remark" />
          <a-table-column :title="$t('giftbag.operate')">
            <template #cell="{ record }">
              <a-space>
                <a-button size="mini" @click="openEdit(record)">{{ $t('button.edit') }}</a-button>
                <a-button size="mini" @click="doToggle(record.id)">{{ $t('giftbag.toggle') }}</a-button>
                <a-popconfirm :content="$t('giftbag.delete.confirm')" @confirm="doDelete(record.id)">
                  <a-button size="mini" status="danger">{{ $t('button.delete') }}</a-button>
                </a-popconfirm>
              </a-space>
            </template>
          </a-table-column>
        </template>
      </a-table>
    </a-card>
    <a-modal v-model:visible="dialog" :title="editing ? $t('giftbag.edit') : $t('giftbag.add')"
             @ok="submit" @cancel="dialog=false" width="720px">
      <a-form ref="formRef" :model="form" :rules="rules" layout="vertical">
        <a-form-item :label="$t('giftbag.name')" field="name" required>
          <a-input v-model="form.name" :placeholder="$t('giftbag.name.ph')" />
        </a-form-item>
        <a-form-item :label="$t('giftbag.remark')" field="remark"><a-input v-model="form.remark" /></a-form-item>
        <a-form-item :label="$t('giftbag.mode')" field="exchangeMode">
          <a-select v-model="form.exchangeMode" @change="onModeChange">
            <a-option :value="1">{{ $t('giftbag.permanent') }}</a-option>
            <a-option :value="2">{{ $t('giftbag.limited') }}</a-option>
          </a-select>
        </a-form-item>
        <template v-if="form.exchangeMode === 2">
          <a-form-item :label="$t('giftbag.start')" field="exchangeStart" required>
            <a-date-picker v-model="startDate" show-time format="YYYY-MM-DD HH:mm:ss"
                           style="width:100%" @change="onStartChange" />
          </a-form-item>
          <a-form-item :label="$t('giftbag.end')" field="exchangeEnd" required>
            <a-date-picker v-model="endDate" show-time format="YYYY-MM-DD HH:mm:ss"
                           style="width:100%" @change="onEndChange" />
          </a-form-item>
        </template>
        <a-form-item :label="$t('giftbag.price')" field="sponsorPrice">
          <a-input-number v-model="form.sponsorPrice" :min="0" style="width:100%" />
        </a-form-item>
        <a-form-item :label="$t('giftbag.reward')">
          <a-space direction="vertical" style="width:100%">
            <a-space>
              <span>{{ $t('giftbag.nx') }}</span><a-input-number v-model="reward.nx" :min="0" @change="formToJson" />
              <span>{{ $t('giftbag.maple') }}</span><a-input-number v-model="reward.maple" :min="0" @change="formToJson" />
              <span>{{ $t('giftbag.meso') }}</span><a-input-number v-model="reward.meso" :min="0" @change="formToJson" />
            </a-space>
            <div v-for="(it, idx) in reward.items" :key="idx" style="display:flex;gap:8px;align-items:center">
              <a-input-number v-model="it.id" :min="0" :placeholder="$t('giftbag.itemId')" @change="formToJson" />
              <a-input-number v-model="it.qty" :min="0" :placeholder="$t('giftbag.qty')" @change="formToJson" />
              <a-input-number v-model="it.period" :min="0" :placeholder="$t('giftbag.period')" @change="formToJson" />
              <a-button size="mini" status="danger" @click="reward.items.splice(idx,1);formToJson()">{{ $t('button.delete') }}</a-button>
            </div>
            <a-button size="mini" @click="reward.items.push({id:0,qty:1,period:0})">{{ $t('giftbag.addItem') }}</a-button>
          </a-space>
        </a-form-item>
        <a-form-item :label="$t('giftbag.rewardJson')">
          <a-textarea v-model="form.rewardJson" :rows="4" @change="jsonToForm" />
          <span class="help">{{ $t('giftbag.json.sync') }}</span>
        </a-form-item>
      </a-form>
    </a-modal>
  </div>
</template>
<script setup lang="ts">
import { ref, reactive, onMounted } from 'vue';
import { Message } from '@arco-design/web-vue';
import { useI18n } from 'vue-i18n';
import dayjs from 'dayjs';
import Breadcrumb from '@/components/breadcrumb/index.vue';
import { deleteGiftBag, listGiftBags, saveGiftBag, toggleGiftBag, GiftBagRecord } from '@/api/sponsorAdmin';
const { t } = useI18n();
const loading = ref(false);
const rows = ref<GiftBagRecord[]>([]);
const dialog = ref(false);
const editing = ref(false);
const formRef = ref();
const startDate = ref<any>(null);
const endDate = ref<any>(null);
interface RewardItem { id: number; qty: number; period: number }
const reward = reactive<{ nx: number; maple: number; meso: number; items: RewardItem[] }>({ nx: 0, maple: 0, meso: 0, items: [] });
const form = reactive<GiftBagRecord>({ name: '', remark: '', exchangeMode: 1, sponsorPrice: 0, rewardJson: '' });
const rules = {
  name: [{ required: true, message: t('giftbag.name.required') }],
  exchangeStart: [{ required: true, message: t('giftbag.start.required') }],
  exchangeEnd: [{ required: true, message: t('giftbag.end.required') }],
};
const fmt = (d: any) => d ? dayjs(d).format('YYYY-MM-DD HH:mm:ss') : '';
const onStartChange = (d: any) => { form.exchangeStart = fmt(d); };
const onEndChange = (d: any) => { form.exchangeEnd = fmt(d); };
const onModeChange = () => {
  if (form.exchangeMode === 1) { form.exchangeStart = ''; form.exchangeEnd = ''; startDate.value = null; endDate.value = null; }
};
const formToJson = () => {
  form.rewardJson = JSON.stringify({
    nx: reward.nx || 0, maple: reward.maple || 0, meso: reward.meso || 0,
    items: reward.items.filter(i => i.id > 0).map(i => ({ id: i.id, qty: i.qty || 0, period: i.period || 0 })),
  });
};
const jsonToForm = () => {
  try {
    const o = JSON.parse(form.rewardJson || '{}');
    reward.nx = o.nx || 0; reward.maple = o.maple || 0; reward.meso = o.meso || 0;
    reward.items = Array.isArray(o.items) ? o.items.map((i: any) => ({ id: i.id || 0, qty: i.qty || 0, period: i.period || 0 })) : [];
  } catch (e) { /* JSON 非法时保留表单原值，提交时需合法 */ }
};
const load = async () => { loading.value = true; try { const { data } = await listGiftBags(); rows.value = data; } finally { loading.value = false; } };
const openCreate = () => {
  editing.value = false;
  Object.assign(form, { name: '', remark: '', exchangeMode: 1, sponsorPrice: 0, rewardJson: '{"nx":0,"maple":0,"meso":0,"items":[]}', exchangeStart: '', exchangeEnd: '' });
  Object.assign(reward, { nx: 0, maple: 0, meso: 0, items: [] });
  startDate.value = null; endDate.value = null; formToJson(); dialog.value = true;
};
const openEdit = (r: GiftBagRecord) => {
  editing.value = true; Object.assign(form, r);
  startDate.value = r.exchangeStart ? dayjs(r.exchangeStart) : null;
  endDate.value = r.exchangeEnd ? dayjs(r.exchangeEnd) : null;
  jsonToForm(); dialog.value = true;
};
const submit = async () => {
  const validError = await formRef.value?.validate();
  if (validError) return;
  try { formToJson(); JSON.parse(form.rewardJson || '{}'); } catch (e) { Message.error(t('giftbag.json.invalid')); return; }
  if (form.exchangeMode === 2 && form.exchangeStart && form.exchangeEnd && form.exchangeStart >= form.exchangeEnd) {
    Message.error(t('giftbag.time.order')); return;
  }
  try { await saveGiftBag(form); Message.success(t('message.success')); dialog.value = false; load(); }
  catch (e: any) { Message.error(e?.message || 'error'); }
};
const doToggle = async (id: number) => { await toggleGiftBag(id); load(); };
const doDelete = async (id: number) => { try { await deleteGiftBag(id); Message.success(t('message.success')); load(); } catch (e: any) { Message.error(e?.response?.data?.message || e?.message || 'error'); } };
onMounted(load);
</script>
<script lang="ts">export default { name: 'GiftBag' };</script>
<style lang="less" scoped>
.help { color: var(--color-text-3); font-size: 12px; }
</style>
