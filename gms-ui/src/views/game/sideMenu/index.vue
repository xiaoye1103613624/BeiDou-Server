<template>
  <div class="container">
    <Breadcrumb />
    <a-card class="general-card" :title="$t('sideMenu.title')">
      <div class="status-bar">
        <a-space wrap :size="12">
          <a-tag color="arcoblue">{{ $t('sideMenu.revision') }}: {{ doc.revision }}</a-tag>
          <a-tag :color="dirty ? 'orange' : 'green'">
            {{ dirty ? $t('sideMenu.dirty') : $t('sideMenu.clean') }}
          </a-tag>
          <a-tag color="gray">{{ $t('sideMenu.count') }}: {{ doc.items.length }}</a-tag>
        </a-space>
        <a-space>
          <a-button @click="loadClick">{{ $t('sideMenu.reload') }}</a-button>
          <a-button type="primary" :loading="saving" @click="saveClick">{{ $t('sideMenu.save') }}</a-button>
        </a-space>
      </div>

      <a-table :columns="columns" :data="rows" row-key="_key" :pagination="false" size="small">
        <template #iconKey="{ record }">
          <a-select v-model="record.iconKey" size="small" :style="{ width: '140px' }" allow-clear>
            <a-option v-for="k in iconKeys" :key="k" :value="k">{{ k }}</a-option>
          </a-select>
        </template>
        <template #kind="{ record }">
          <a-tag :color="record.kind === 'folder' ? 'purple' : 'arcoblue'">
            {{ record.kind === 'folder' ? $t('sideMenu.folder') : $t('sideMenu.leaf') }}
          </a-tag>
        </template>
        <template #action="{ record }">
          <a-select v-if="record.kind === 'leaf'" v-model="record.action" size="small" :style="{ width: '130px' }">
            <a-option value="Builtin">Builtin</a-option>
            <a-option value="NpcScript">NpcScript</a-option>
            <a-option value="ChatCmd">ChatCmd</a-option>
          </a-select>
          <span v-else>-</span>
        </template>
        <template #arg="{ record }">
          <a-select v-if="record.kind === 'leaf' && record.action === 'Builtin'" v-model="record.arg"
            size="small" :style="{ width: '150px' }" allow-clear>
            <a-option v-for="f in features.filter((x) => x.enabled)" :key="f.id" :value="f.id">
              {{ f.title }} ({{ f.id }})
            </a-option>
          </a-select>
          <a-input v-else-if="record.kind === 'leaf'" v-model="record.arg" size="small"
            :placeholder="$t('sideMenu.argHint')" />
          <span v-else>-</span>
        </template>
        <template #operation="{ record }">
          <a-space>
            <a-link @click="openEdit(record)">{{ $t('sideMenu.edit') }}</a-link>
            <a-link @click="move(record, -1)">↑</a-link>
            <a-link @click="move(record, 1)">↓</a-link>
            <a-popconfirm :content="$t('sideMenu.confirmDelete')" @confirm="remove(record)">
              <a-link status="danger">{{ $t('sideMenu.delete') }}</a-link>
            </a-popconfirm>
          </a-space>
        </template>
      </a-table>

      <div class="toolbar">
        <a-space>
          <a-button type="primary" @click="openAdd('folder')">{{ $t('sideMenu.addFolder') }}</a-button>
          <a-button @click="openAdd('leaf')">{{ $t('sideMenu.addLeaf') }}</a-button>
        </a-space>
      </div>
    </a-card>

    <a-modal v-model:visible="modalVisible" :title="editing ? $t('sideMenu.edit') : $t('sideMenu.add')"
      :on-before-ok="saveItem">
      <a-form :model="form" layout="vertical">
        <a-form-item :label="$t('sideMenu.id')">
          <a-input v-model="form.id" :disabled="editing" />
        </a-form-item>
        <a-form-item :label="$t('sideMenu.name')"><a-input v-model="form.title" /></a-form-item>
        <a-form-item :label="$t('sideMenu.parent')">
          <a-select v-model="parentIdModel" allow-clear>
            <a-option value="">(root)</a-option>
            <a-option v-for="f in folders" :key="f.id" :value="f.id">{{ f.title }}</a-option>
          </a-select>
        </a-form-item>
        <a-form-item :label="$t('sideMenu.kind')">
          <a-select v-model="form.kind">
            <a-option value="folder">{{ $t('sideMenu.folder') }}</a-option>
            <a-option value="leaf">{{ $t('sideMenu.leaf') }}</a-option>
          </a-select>
        </a-form-item>
        <a-form-item :label="$t('sideMenu.order')"><a-input-number v-model="form.order" /></a-form-item>
        <a-form-item :label="$t('sideMenu.enabled')">
          <a-switch v-model="form.enabled" />
        </a-form-item>
      </a-form>
    </a-modal>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue';
import { Message } from '@arco-design/web-vue';
import { useI18n } from 'vue-i18n';
import Breadcrumb from '@/components/breadcrumb/index.vue';
import {
  getSideMenu, saveSideMenu, listBindableFeatures, listIconKeys,
  type SideMenuDocument, type SideMenuItem, type BindableFeature,
} from '@/api/sideMenu';

const { t } = useI18n();

const doc = reactive<SideMenuDocument>({
  schemaVersion: 1, revision: 0, features: [], icons: [], items: [],
});
const features = ref<BindableFeature[]>([]);
const iconKeys = ref<string[]>([]);
const dirty = ref(false);
const saving = ref(false);
const original = ref('');

type Row = SideMenuItem & { _key: string };
const columns = [
  { title: () => t('sideMenu.id'), dataIndex: 'id' },
  { title: () => t('sideMenu.name'), dataIndex: 'title', editable: true },
  { title: () => t('sideMenu.kind'), slotName: 'kind' },
  { title: () => t('sideMenu.parent'), dataIndex: 'parentId' },
  { title: () => t('sideMenu.order'), dataIndex: 'order' },
  { title: 'iconKey', slotName: 'iconKey' },
  { title: () => t('sideMenu.action'), slotName: 'action' },
  { title: () => t('sideMenu.arg'), slotName: 'arg' },
  { title: () => t('sideMenu.operation'), slotName: 'operation' },
];

const rows = computed<Row[]>(() =>
  doc.items.map((it) => ({ ...it, _key: it.id }))
);
const folders = computed(() => doc.items.filter((i) => i.kind === 'folder'));

function markDirty() { dirty.value = true; }

async function loadClick() {
  try {
    const [menu, fs, icons] = await Promise.all([
      getSideMenu(), listBindableFeatures(), listIconKeys(),
    ]);
    features.value = (fs as any).data ?? fs;
    iconKeys.value = (icons as any).data ?? icons;
    const snap: any = menu;
    doc.revision = snap.revision ?? 0;
    if (snap.jsonText) {
      const parsed = JSON.parse(snap.jsonText);
      doc.schemaVersion = parsed.schemaVersion ?? 1;
      doc.items = parsed.items ?? [];
      doc.features = parsed.features ?? [];
      doc.icons = parsed.icons ?? [];
    } else {
      doc.items = [];
    }
    original.value = JSON.stringify(doc.items);
    dirty.value = false;
    Message.success(t('sideMenu.message.loaded'));
  } catch (e: any) {
    Message.error(e?.message || t('sideMenu.message.failed'));
  }
}

function serializeItems(): string {
  const payload = {
    schemaVersion: doc.schemaVersion,
    revision: doc.revision + 1,
    features: doc.features,
    icons: doc.icons,
    items: doc.items.map(({ ...rest }) => rest),
  };
  return JSON.stringify(payload);
}

async function saveClick() {
  saving.value = true;
  try {
    const res: any = await saveSideMenu(serializeItems(), 'web-edit');
    doc.revision = res?.revision ?? doc.revision + 1;
    original.value = JSON.stringify(doc.items);
    dirty.value = false;
    Message.success(t('sideMenu.message.saved'));
  } catch (e: any) {
    Message.error(e?.message || t('sideMenu.message.failed'));
  } finally {
    saving.value = false;
  }
}

const modalVisible = ref(false);
const editing = ref(false);
const form = reactive<SideMenuItem>({
  id: '', parentId: '', kind: 'leaf', enabled: true, title: '',
  iconKey: '', order: 0, action: 'Builtin', arg: '',
});
const parentIdModel = computed<string>({
  get: () => form.parentId ?? '',
  set: (v: string) => { form.parentId = v || ''; },
});

function openAdd(kind: 'folder' | 'leaf') {
  editing.value = false;
  Object.assign(form, {
    id: `item_${Date.now()}`, parentId: '', kind, enabled: true,
    title: '', iconKey: '', order: doc.items.length * 10 + 10,
    action: 'Builtin', arg: '',
  });
  modalVisible.value = true;
}
function openEdit(row: Row) {
  editing.value = true;
  Object.assign(form, { ...row });
  modalVisible.value = true;
}
function saveItem(): boolean {
  if (!form.id || !form.title) {
    Message.warning(t('sideMenu.message.required'));
    return false;
  }
  if (editing.value) {
    const idx = doc.items.findIndex((i) => i.id === form.id);
    if (idx >= 0) doc.items[idx] = { ...form };
  } else {
    doc.items.push({ ...form });
  }
  markDirty();
  modalVisible.value = false;
  return true;
}
function remove(row: Row) {
  doc.items = doc.items.filter((i) => i.id !== row.id);
  // 子项一并删除
  doc.items = doc.items.filter((i) => i.parentId !== row.id);
  markDirty();
}
function move(row: Row, delta: number) {
  // 同父级内按 order 交换排序
  const siblings = doc.items.filter((i) => i.parentId === row.parentId).sort((a, b) => a.order - b.order);
  const idx = siblings.findIndex((i) => i.id === row.id);
  const target = siblings[idx + delta];
  if (!target) return;
  const a = row.order;
  row.order = target.order;
  target.order = a;
  markDirty();
}

onMounted(loadClick);
</script>

<style scoped>
.status-bar { display: flex; justify-content: space-between; align-items: center; margin-bottom: 12px; }
.toolbar { margin-top: 12px; }
</style>
