<template>
  <PageContainer :title="$t('menu.client.skillScheme')" :description="$t('clientSkillScheme.desc')">
    <a-alert type="info" class="mb-alert">{{ $t('clientSkillScheme.hint') }}</a-alert>

    <div class="scheme-layout">
      <a-card class="scheme-layout__left" size="small" :title="$t('clientSkillScheme.schemes')">
        <SchemeList
          :schemes="schemes"
          :active-id="currentId"
          :initializing="initializing"
          @select="selectScheme"
          @copy="copyScheme"
          @activate="activateScheme"
          @init="initBaseline"
        />
      </a-card>

      <a-card class="scheme-layout__mid" size="small" :title="$t('clientSkillScheme.skillTree')">
        <SkillTree
          :nodes="treeNodes"
          :selected-id="selectedSkillId"
          :changed-ids="changedSkillIds"
          @select="selectedSkillId = $event"
        />
      </a-card>

      <a-card class="scheme-layout__right" size="small">
        <LevelEditor
          v-if="current && selectedSkillId"
          :skill-id="selectedSkillId"
          :skill-name="nodeMap[selectedSkillId]?.name || String(selectedSkillId)"
          :desc="nodeMap[selectedSkillId]?.desc || ''"
          :readonly="current.kind === 'CLIENT_BASELINE'"
          :metas="metas"
          :entries="entries"
          :baseline-entries="baselineEntries"
          :diff="diff"
          @edit="onEdit"
        />
        <a-empty v-else :description="$t('clientSkillScheme.empty')" />
      </a-card>
    </div>
  </PageContainer>
</template>

<script setup lang="ts">
import { computed, onMounted, ref } from 'vue';
import { Message, Modal } from '@arco-design/web-vue';
import PageContainer from '@/components/page-container/index.vue';
import SchemeList from './components/SchemeList.vue';
import SkillTree from './components/SkillTree.vue';
import LevelEditor from './components/LevelEditor.vue';
import {
  listSchemes, fieldMeta, skillTree, initBaseline as apiInit, copyScheme as apiCopy,
  updateEntry as apiUpdate, diffScheme, activateScheme as apiActivate, getEntries,
  type SkillScheme, type FieldMeta, type SkillTreeNode, type SchemeEntries, type SchemeDiff,
} from '@/api/skillScheme';

const schemes = ref<SkillScheme[]>([]);
const metas = ref<FieldMeta[]>([]);
const treeNodes = ref<SkillTreeNode[]>([]);
const currentId = ref<number | undefined>(undefined);
const selectedSkillId = ref<number | undefined>(undefined);
const entries = ref<SchemeEntries>({});
const baselineEntries = ref<SchemeEntries>({});
const diff = ref<SchemeDiff>({});
const initializing = ref(false);

const current = computed(() => schemes.value.find((s) => s.id === currentId.value));
const baseline = computed(() => schemes.value.find((s) => s.kind === 'CLIENT_BASELINE'));
const nodeMap = computed(() => Object.fromEntries(treeNodes.value.map((n) => [n.id, n])));
const changedSkillIds = computed(() => new Set(Object.keys(diff.value)));

async function loadAll() {
  const [ss, fm, st] = await Promise.all([listSchemes(), fieldMeta(), skillTree()]);
  schemes.value = ss.data;
  metas.value = fm.data;
  treeNodes.value = st.data;
  if (!currentId.value && schemes.value.length) currentId.value = schemes.value[0].id;
  if (currentId.value) await selectScheme(currentId.value);
}

async function selectScheme(id: number) {
  currentId.value = id;
  const [en, df] = await Promise.all([getEntries(id), diffScheme(id)]);
  entries.value = en.data;
  diff.value = df.data;
  if (baseline.value && baseline.value.id !== id) {
    baselineEntries.value = (await getEntries(baseline.value.id!)).data;
  } else {
    baselineEntries.value = en.data;
  }
  if (!selectedSkillId.value || !entries.value[String(selectedSkillId.value)]) {
    selectedSkillId.value = Object.keys(entries.value).map(Number)[0];
  }
}

function initBaseline() {
  // 第1项：前端双重保护——已有基线直接拒绝，不再弹「是否 force 覆盖」
  if (baseline.value) {
    Message.warning('客户端版本已初始化，禁止重复初始化（会覆盖基线并使副本差异漂移）');
    return;
  }
  initializing.value = true;
  apiInit('', false)
    .then(() => {
      Message.success('已初始化客户端版本（只读基线）');
      currentId.value = undefined;
      selectedSkillId.value = undefined;
      return loadAll();
    })
    .finally(() => {
      initializing.value = false;
    });
}

function copyScheme(id: number) {
  Modal.prompt({
    title: '复制为新方案',
    content: '新方案名',
    onOk: async (name: string) => {
      const r = await apiCopy(id, name || '技改方案');
      Message.success('已复制，可在副本上修改并开启');
      await loadAll();
      await selectScheme(r.data.id!);
    },
  });
}

function activateScheme(id: number) {
  const target = schemes.value.find((s) => s.id === id);
  const isBaseline = target?.kind === 'CLIENT_BASELINE';
  Modal.confirm({
    title: isBaseline ? '切回客户端版本' : '开启方案',
    content: isBaseline
      ? '将清空所有技改覆盖，回到纯客户端数值（战斗与 UI 均以客户端版本为准）。'
      : '全局唯一开启：将热载该方案数值并向在线玩家下发覆盖包，其它方案自动关闭。',
    onOk: async () => {
      const r = await apiActivate(id);
      Message.success(`已开启，差异技能数=${r.data.diffSkills}`);
      await loadAll();
    },
  });
}

async function onEdit(skillId: number, level: number, field: string, value: number) {
  if (!currentId.value) return;
  const full = { ...(entries.value[String(skillId)]?.[String(level)] || {}), [field]: value };
  await apiUpdate(currentId.value, skillId, level, full);
  await selectScheme(currentId.value);
  Message.success('已保存');
}

onMounted(loadAll);
</script>

<style scoped>
.mb-alert { margin-bottom: 12px; }
.scheme-layout { display: grid; grid-template-columns: 250px 300px minmax(0, 1fr); gap: 12px; height: calc(100vh - 220px); }
.scheme-layout__left,
.scheme-layout__mid,
.scheme-layout__right { min-height: 0; overflow: hidden; }
.scheme-layout__left :deep(.arco-card-body),
.scheme-layout__mid :deep(.arco-card-body),
.scheme-layout__right :deep(.arco-card-body) { height: calc(100% - 40px); overflow: auto; }
</style>
