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
    <!--
      [修复 2026-12-08] Arco Design Vue 2.44 的 a-table 不支持全局 #bodyCell 插槽：
      table-td.js:141-161 只认 slots.default / slots.cell / column.slots.cell / column.render / column.slotName。
      旧写法 <template #bodyCell> 被完全忽略 → 单元格走默认 dataIndex 渲染，record 无顶层字段 → 字段列全空白。
      改为 column.render 函数（每列在 columns computed 里自带渲染），与 Arco 2.x 契约一致。
    -->
    <a-table
      :columns="columns"
      :data="rows"
      :pagination="false"
      size="small"
      :scroll="{ y: 'calc(100vh - 360px)' }"
      row-key="level"
    />
  </div>
</template>

<script setup lang="ts">
import { getIconUrl } from '@/utils/mapleStoryAPI';
import { computed, h, ref, resolveComponent, watch } from 'vue';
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

// Arco 2.x 走 column.render(data) 渲染单元格（data = { record, column, ... }）。
// 用 resolveComponent 引用全局注册的 Arco 组件，避免响应式丢失。
const columns = computed<TableColumnData[]>(() => {
  const AInputNumber = resolveComponent('a-input-number');
  const ATag = resolveComponent('a-tag');
  // TableColumnData 类型定义不含 key，但 Arco 运行时读 column.key；用断言保留该字段。
  const levelCol = {
    title: '等级',
    key: 'level',
    dataIndex: 'level',
    width: 90,
    fixed: 'left',
    render: (data: any) => {
      const record = data.record as any;
      return h('span', [
        h('b', `Lv ${record.level}`),
        record.changed ? h(ATag, { color: 'orange', size: 'small' }, { default: () => '改' }) : null,
      ]);
    },
  } as TableColumnData;
  // [字段真实性 2026-12-08] 只显示该技能真实拥有的字段列（2A：有就显示、没有就不显示）。
  // 新基线快照只写 WZ 真实字段；这里从该技能所有等级的 entries key 并集取列，
  // 再与全局 metas（字段名→中文标签）取交集——未登记字段不显示，WZ 无值的字段不出现。
  const metaByKey = new Map(props.metas.map((m) => [String(m.key), m.label]));
  const presentKeys = new Set<string>();
  for (const lv of Object.values(props.entries[String(props.skillId)] || {})) {
    for (const k of Object.keys(lv || {})) presentKeys.add(k);
  }
  for (const lv of Object.values(props.baselineEntries[String(props.skillId)] || {})) {
    for (const k of Object.keys(lv || {})) presentKeys.add(k);
  }
  const fieldCols = Array.from(presentKeys)
    .filter((key) => metaByKey.has(key))
    .map((key) => ({
      title: metaByKey.get(key)!,
      key,
      dataIndex: key,
      width: 110,
      render: (data: any) => {
        const record = data.record as any;
        const value = record.fields?.[key];
        const isDiff = (record.diffKeys || []).includes(key);
        const cell = (children: any) => h('div', { class: ['cell', { diff: isDiff }] }, children);
        if (props.readonly) {
          return cell([h('span', String(value ?? ''))]);
        }
        const children: any[] = [
          h(AInputNumber, {
            value,
            controls: false,
            size: 'small',
            onChange: (v: number | undefined) => onEdit(record.level, key, v ?? 0),
          }),
        ];
        if (record.baseline?.[key] !== undefined) {
          children.push(h('span', { class: 'cell__delta' }, `V1: ${record.baseline[key]}`));
        }
        return cell(children);
      },
    })) as TableColumnData[];
  return [levelCol, ...fieldCols];
});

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
