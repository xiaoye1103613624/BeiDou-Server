<template>
  <div class="skill-tree">
    <div class="skill-tree__toolbar">
      <a-input v-model="keyword" allow-clear placeholder="搜索技能名 / ID" size="small" />
      <a-switch v-model="onlyDiff" size="small">
        <template #checked>只看差异</template>
        <template #unchecked>全部</template>
      </a-switch>
    </div>

    <!-- 搜索时：跨职业直接给扁平结果，方便定位 -->
    <div v-if="keyword.trim()" class="skill-tree__list">
      <div
        v-for="n in searchResult"
        :key="n.id"
        :class="['skill-node', { active: n.id === selectedId, changed: changedIds.has(String(n.id)) }]"
        @click="$emit('select', n.id)"
      >
        <img class="skill-node__icon" :src="getIconUrl('skill', n.id)" :alt="n.name" @error="onIconError" />
        <span class="skill-node__name">{{ n.name }}</span>
        <span class="skill-node__id">#{{ n.id }}</span>
        <a-badge v-if="changedIds.has(String(n.id))" status="warning" text="改" />
      </div>
      <a-empty v-if="searchResult.length === 0" description="无匹配技能" />
    </div>

    <!-- 非搜索：大职业 → 几转 → 技能 三级懒加载 -->
    <div v-else class="skill-tree__list">
      <div v-for="group in jobGroups" :key="group.key" class="job-group">
        <div class="job-group__head" @click="toggleJob(group.key)">
          <span class="job-group__arrow">{{ expandedJobs.has(group.key) ? '▼' : '▶' }}</span>
          <b>{{ group.label }}</b>
          <span class="job-group__count">{{ group.nodes.length }}</span>
        </div>

        <template v-if="expandedJobs.has(group.key)">
          <!-- 新手/无转数职业：直接列技能，不再显示「几转」层 -->
          <template v-if="group.tiers.length <= 1 && group.tiers[0]?.tier === 0">
            <div
              v-for="n in group.tiers[0]?.nodes || []"
              :key="n.id"
              :class="['skill-node', 'skill-node--leaf', { active: n.id === selectedId, changed: changedIds.has(String(n.id)) }]"
              @click="$emit('select', n.id)"
            >
              <img class="skill-node__icon" :src="getIconUrl('skill', n.id)" :alt="n.name" @error="onIconError" />
              <span class="skill-node__name">{{ n.name }}</span>
              <span class="skill-node__id">#{{ n.id }}</span>
              <a-badge v-if="changedIds.has(String(n.id))" status="warning" text="改" />
            </div>
          </template>

          <!-- 有转数的职业：先显示几转，点开才显示该转技能 -->
          <template v-else>
            <div v-for="tier in group.tiers" :key="tier.tier" class="tier-group">
              <div class="tier-group__head" @click="toggleTier(group.key, tier.tier)">
                <span class="tier-group__arrow">{{ expandedTiers.has(tierKey(group.key, tier.tier)) ? '▼' : '▶' }}</span>
                <span>{{ tierLabel(tier.tier) }}</span>
                <span class="tier-group__count">{{ tier.nodes.length }}</span>
              </div>
              <template v-if="expandedTiers.has(tierKey(group.key, tier.tier))">
                <div
                  v-for="n in tier.nodes"
                  :key="n.id"
                  :class="['skill-node', 'skill-node--leaf', { active: n.id === selectedId, changed: changedIds.has(String(n.id)) }]"
                  @click="$emit('select', n.id)"
                >
                  <img class="skill-node__icon" :src="getIconUrl('skill', n.id)" :alt="n.name" @error="onIconError" />
                  <span class="skill-node__name">{{ n.name }}</span>
                  <span class="skill-node__id">#{{ n.id }}</span>
                  <a-badge v-if="changedIds.has(String(n.id))" status="warning" text="改" />
                </div>
              </template>
            </div>
          </template>
        </template>
      </div>
      <a-empty v-if="jobGroups.length === 0" description="无技能数据" />
    </div>
  </div>
</template>

<script setup lang="ts">
import { getIconUrl } from '@/utils/mapleStoryAPI';
import { computed, ref, watch } from 'vue';
import type { SkillTreeNode } from '@/api/skillScheme';

const props = defineProps<{
  nodes: SkillTreeNode[];
  selectedId?: number;
  changedIds: Set<string>;
}>();
defineEmits<{ (e: 'select', id: number): void }>();

const keyword = ref('');
const onlyDiff = ref(false);
const expandedJobs = ref<Set<string>>(new Set());
const expandedTiers = ref<Set<string>>(new Set());

const tierLabel = (t: number) => ['新手', '一转', '二转', '三转', '四转', '五转', '六转'][t] || `${t}转`;
const tierKey = (job: string, tier: number) => `${job}:${tier}`;

const visibleNodes = computed(() =>
  props.nodes.filter((n) => !onlyDiff.value || props.changedIds.has(String(n.id)))
);

const searchResult = computed(() => {
  const kw = keyword.value.trim().toLowerCase();
  if (!kw) return [];
  return visibleNodes.value.filter(
    (n) => String(n.id).includes(kw) || n.name.toLowerCase().includes(kw)
  );
});

interface TierGroup { tier: number; nodes: SkillTreeNode[] }
interface JobGroup { key: string; label: string; nodes: SkillTreeNode[]; tiers: TierGroup[] }

const jobGroups = computed<JobGroup[]>(() => {
  const byJob = new Map<string, SkillTreeNode[]>();
  for (const n of visibleNodes.value) {
    if (!byJob.has(n.jobGroup)) byJob.set(n.jobGroup, []);
    byJob.get(n.jobGroup)!.push(n);
  }
  const groups: JobGroup[] = [];
  for (const [key, nodes] of byJob) {
    const byTier = new Map<number, SkillTreeNode[]>();
    for (const n of nodes) {
      if (!byTier.has(n.tier)) byTier.set(n.tier, []);
      byTier.get(n.tier)!.push(n);
    }
    const tiers: TierGroup[] = Array.from(byTier.entries())
      .sort((a, b) => a[0] - b[0])
      .map(([tier, tn]) => ({ tier, nodes: tn }));
    groups.push({ key, label: nodes[0]?.jobLabel || key, nodes, tiers });
  }
  return groups;
});

function toggleJob(key: string) {
  const next = new Set(expandedJobs.value);
  next.has(key) ? next.delete(key) : next.add(key);
  expandedJobs.value = next;
}
function toggleTier(job: string, tier: number) {
  const key = tierKey(job, tier);
  const next = new Set(expandedTiers.value);
  next.has(key) ? next.delete(key) : next.add(key);
  expandedTiers.value = next;
}
function onIconError(e: Event) {
  const el = e.target as HTMLImageElement;
  el.style.visibility = 'hidden';
}

// 选中技能后自动展开其所属职业与转数层级，避免"选了却看不到节点"
watch(
  () => props.selectedId,
  (id) => {
    if (!id) return;
    const node = props.nodes.find((n) => n.id === id);
    if (!node) return;
    expandedJobs.value = new Set(expandedJobs.value).add(node.jobGroup);
    expandedTiers.value = new Set(expandedTiers.value).add(tierKey(node.jobGroup, node.tier));
  },
  { immediate: true }
);
</script>

<style scoped>
.skill-tree { display: flex; flex-direction: column; height: 100%; }
.skill-tree__toolbar { display: flex; gap: 10px; align-items: center; padding: 8px 4px; }
.skill-tree__list { flex: 1; overflow-y: auto; }
.job-group__head, .tier-group__head { display: flex; align-items: center; gap: 6px; padding: 6px 8px; cursor: pointer; font-size: 13px; user-select: none; }
.job-group__head:hover, .tier-group__head:hover { background: var(--color-fill-1); }
.job-group__head b { font-weight: 600; }
.job-group__arrow, .tier-group__arrow { color: var(--color-text-3); font-size: 10px; width: 10px; }
.tier-group__head { padding-left: 20px; color: var(--color-text-2); }
.job-group__count, .tier-group__count { margin-left: auto; color: var(--color-text-3); font-size: 11px; }
.skill-node { display: flex; align-items: center; gap: 8px; padding: 5px 8px; cursor: pointer; border-radius: 4px; }
.skill-node--leaf { padding-left: 36px; }
.skill-node:hover { background: var(--color-fill-1); }
.skill-node.active { background: var(--color-primary-light-1); }
.skill-node.changed .skill-node__name { font-weight: 600; }
.skill-node__icon { width: 28px; height: 28px; object-fit: contain; background: var(--color-fill-2); border-radius: 4px; flex: none; }
.skill-node__name { font-size: 12px; flex: 1; overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
.skill-node__id { color: var(--color-text-3); font-size: 11px; flex: none; }
</style>
