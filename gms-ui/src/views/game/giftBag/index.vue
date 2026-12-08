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
    <a-modal v-model:visible="dialog" :title="editing ? $t('giftbag.edit') : $t('giftbag.add')" @ok="submit" @cancel="dialog=false">
      <a-form :model="form" layout="vertical">
        <a-form-item :label="$t('giftbag.name')" required><a-input v-model="form.name" /></a-form-item>
        <a-form-item :label="$t('giftbag.remark')"><a-input v-model="form.remark" /></a-form-item>
        <a-form-item :label="$t('giftbag.mode')">
          <a-select v-model="form.exchangeMode">
            <a-option :value="1">{{ $t('giftbag.permanent') }}</a-option>
            <a-option :value="2">{{ $t('giftbag.limited') }}</a-option>
          </a-select>
        </a-form-item>
        <template v-if="form.exchangeMode === 2">
          <a-form-item :label="$t('giftbag.start')"><a-input placeholder="yyyy-MM-dd HH:mm:ss" v-model="form.exchangeStart" /></a-form-item>
          <a-form-item :label="$t('giftbag.end')"><a-input placeholder="yyyy-MM-dd HH:mm:ss" v-model="form.exchangeEnd" /></a-form-item>
        </template>
        <a-form-item :label="$t('giftbag.price')"><a-input-number v-model="form.sponsorPrice" :min="0" /></a-form-item>
        <a-form-item :label="$t('giftbag.reward')">
          <a-textarea v-model="form.rewardJson" :rows="4" placeholder='{"nx":0,"maple":0,"meso":0,"items":[{"id":0,"qty":0,"period":0}]}' />
        </a-form-item>
      </a-form>
    </a-modal>
  </div>
</template>
<script setup lang="ts">
import { ref, reactive, onMounted } from 'vue';
import { Message } from '@arco-design/web-vue';
import { useI18n } from 'vue-i18n';
import Breadcrumb from '@/components/breadcrumb/index.vue';
import { deleteGiftBag, listGiftBags, saveGiftBag, toggleGiftBag, GiftBagRecord } from '@/api/sponsorAdmin';
const { t } = useI18n();
const loading = ref(false);
const rows = ref<GiftBagRecord[]>([]);
const dialog = ref(false);
const editing = ref(false);
const form = reactive<GiftBagRecord>({ name: '', remark: '', exchangeMode: 1, sponsorPrice: 0, rewardJson: '' });
const load = async () => { loading.value = true; try { const { data } = await listGiftBags();
  rows.value = data; } finally { loading.value = false; } };
const openCreate = () => { editing.value = false; Object.assign(form, { name: '', remark: '', exchangeMode: 1, sponsorPrice: 0, rewardJson: '', exchangeStart: '', exchangeEnd: '' }); dialog.value = true; };
const openEdit = (r: GiftBagRecord) => { editing.value = true; Object.assign(form, r); dialog.value = true; };
const submit = async () => { try { await saveGiftBag(form); Message.success('保存成功'); dialog.value = false; load(); } catch (e: any) { Message.error(e?.message || 'error'); } };
const doToggle = async (id: number) => { await toggleGiftBag(id); load(); };
const doDelete = async (id: number) => { await deleteGiftBag(id); Message.success('删除成功'); load(); };
onMounted(load);
</script>
<script lang="ts">export default { name: 'GiftBag' };</script>
<style lang="less" scoped></style>
