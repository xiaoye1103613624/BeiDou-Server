<template>
  <div class="level-editor">
    <div class="level-editor__head">
      <img class="level-editor__icon" :src="getIconUrl('skill', skillId)" :alt="skillName" />
      <div class="level-editor__headinfo">
        <div class="level-editor__title">{{ skillName }} <small>#{{ skillId }}</small></div>
        <div class="level-editor__sub">
          {{ readonly ? '客户端版本（只读基线，请复制后修改）' : '相对「客户端版本」显示差异；改动立即保存' }}
        </div>
        <!-- 第4项：技能描述内容（String.wz Skill.img/desc） -->
        <div v-if="desc" class="level-editor__desc" :title="desc">{{ desc }}</div>
      </div>
      <a-switch v-model="onlyDiffLevels" size="small">只看差异等级</a-switch>
    </div>

    <!-- 第4项：等级严格升序（1→N），不再把满级顶到第一行 -->
    <a-table
      :columns="columns"
      :data="rows"
      :pagination="false"
      size="small"
      :scroll="{ y: 'calc(100vh - 360px)' }"
      row-key="level"
    >
      <template #bodyCell="{ column, record }">
        <template v-if="column.key === 'level'">
          <b>Lv {{ record.level }}</b>
          <a-tag v-if="record.changed" color="orange" size="small">改</a-tag>
        </template>
        <template v-else>
          <!-- 用 column.key 作为字段名（与 fieldKeys 同源），不再依赖插槽里的 dataIndex -->
          <div class="cell" :class="{ diff: record.diffKeys.includes(String(column.key)) }">
            <template v-if="!readonly">
              <a-input-number
                :value="record.fields[String(column.key)]"
                :controls="false"
                size="small"
                @change="(v) => onEdit(record.level, String(column.key), (v as number | undefined) ?? 0)"
              />
              <span class="cell__delta" v-if="record.baseline[String(column.key)] !== undefined">
                V1: {{ record.baseline[String(column.key)] }}
              </span>
            </template>
            <template v-else>
              <span>{{ record.fields[String(column.key)] }}</span>
            </template>
          </div>
        </template>
      </template>
    </a-table>
  </div>
</template>

<script setup lang="ts">
import { getIconUrl } from '@/utils/mapleStoryAPI';
import { computed, ref, watch } from 'vue';
import type { TableColumnData } from '@arco-design/web-vue';
import type { FieldMeta, SchemeEntries, SchemeDiff } from '@/api/skillScheme';

const props = defineProps<{
  skillId: number;
  skillName: string;
  desc: string;
  readonly: boolean;
  metas: FieldMeta[];
  entries: SchemeEntries;
  baselineEntries: SchemeEntries;
  diff: SchemeDiff;
}>();
const emit = defineEmits<{
  (e: 'edit', skillId: number, level: number, field: string, value: number): void;
}>();

const onlyDiffLevels = ref(false);

const columns = computed<TableColumnData[]>(() => [
  { title: '等级', key: 'level', dataIndex: 'level', width: 90, fixed: 'left' },
  ...props.metas.map((m) => ({ title: m.label, key: m.key, dataIndex: m.key, width: 110 })),
]);

const skillLevels = computed(() => props.entries[String(props.skillId)] || {});
const skillBase = computed(() => props.baselineEntries[String(props.skillId)] || {});
const skillDiff = computed(() => props.diff[String(props.skillId)] || {});

const rows = computed(() => {
  const result: any[] = [];
  const levels = Array.from(new Set([...Object.keys(skillLevels.value), ...Object.keys(skillBase.value)]))
    .map(Number)
    .sort((a, b) => a - b); // 严格升序，满级自然在最后一行
  for (const level of levels) {
    const changed = !!skillDiff.value[String(level)];
    if (onlyDiffLevels.value && !changed) continue;
    result.push({
      level,
      changed,
      fields: skillLevels.value[String(level)] || {},
      baseline: skillBase.value[String(level)] || {},
      diffKeys: Object.keys(skillDiff.value[String(level)] || {}),
    });
  }
  return result;
});

watch(
  () => props.skillId,
  () => {
    onlyDiffLevels.value = false;
  }
);

function onEdit(level: number, field: string, value: number) {
  if (value === undefined || Number.isNaN(value)) return;
  emit('edit', props.skillId, level, field, value);
}
</script>

<style scoped>
.level-editor { display: flex; flex-direction: column; height: 100%; }
.level-editor__head { display: flex; align-items: flex-start; gap: 12px; padding: 8px 4px 12px; }
.level-editor__icon { width: 48px; height: 48px; object-fit: contain; background: var(--color-fill-2); border-radius: 6px; flex: none; }
.level-editor__headinfo { flex: 1; min-width: 0; }
.level-editor__title { font-size: 16px; font-weight: 600; }
.level-editor__title small { color: var(--color-text-3); font-weight: 400; }
.level-editor__sub { color: var(--color-text-3); font-size: 12px; margin-top: 2px; }
.level-editor__desc { color: var(--color-text-2); font-size: 12px; margin-top: 6px; line-height: 1.5; max-height: 60px; overflow: auto; white-space: pre-wrap; }
.level-editor__head .arco-switch { margin-left: auto; flex: none; }
.cell { display: flex; flex-direction: column; gap: 2px; }
.cell.diff { background: var(--color-warning-light-1); border-radius: 3px; }
.cell__delta { font-size: 10px; color: var(--color-text-3); }
</style>
