<template>
  <div class="scheme-list">
    <div class="scheme-list__head">
      <span>方案（{{ schemes.length }}）</span>
      <!-- 第1项：已有客户端版本时禁用初始化，杜绝重复点击覆盖 -->
      <a-tooltip v-if="hasBaseline" content="已初始化客户端版本；重复初始化会覆盖基线并使副本差异漂移，已禁止">
        <a-button size="small" type="outline" long disabled>已初始化客户端版本</a-button>
      </a-tooltip>
      <a-button v-else size="small" type="outline" long :loading="initializing" @click="$emit('init')">
        从客户端初始化
      </a-button>
    </div>
    <a-list size="small" :bordered="false">
      <a-list-item
        v-for="s in schemes"
        :key="s.id"
        :class="['scheme-item', { selected: s.id === activeId, locked: s.kind === 'CLIENT_BASELINE', enabled: s.active === 1 }]"
        @click="s.id && $emit('select', s.id)"
      >
        <div class="scheme-item__row">
          <!-- 第2项：醒目展示唯一开启状态 -->
          <a-tag v-if="s.active === 1" color="green">★ 已开启</a-tag>
          <a-tag v-else-if="s.kind === 'CLIENT_BASELINE'" color="gray">客户端版本</a-tag>
          <a-tag v-else color="blue">副本</a-tag>
          <span class="scheme-item__name">{{ s.name }}</span>
        </div>
        <div class="scheme-item__actions">
          <a-button size="small" @click.stop="s.id && $emit('copy', s.id)">复制</a-button>
          <!-- 第2项：互斥唯一；已开启的禁用；基线可开启（=回到纯客户端数值） -->
          <a-tooltip v-if="s.active === 1" content="当前已开启（全局唯一）">
            <a-button size="small" type="primary" disabled>已开启</a-button>
          </a-tooltip>
          <a-button v-else size="small" type="primary" @click.stop="s.id && $emit('activate', s.id)">
            {{ s.kind === 'CLIENT_BASELINE' ? '切回此版本' : '开启' }}
          </a-button>
        </div>
      </a-list-item>
    </a-list>
  </div>
</template>

<script setup lang="ts">
import { computed } from 'vue';
import type { SkillScheme } from '@/api/skillScheme';

const props = defineProps<{
  schemes: SkillScheme[];
  activeId?: number;
  initializing?: boolean;
}>();
defineEmits<{
  (e: 'select', id: number): void;
  (e: 'copy', id: number): void;
  (e: 'activate', id: number): void;
  (e: 'init'): void;
}>();

const hasBaseline = computed(() => props.schemes.some((s) => s.kind === 'CLIENT_BASELINE'));
</script>

<style scoped>
.scheme-list__head { display: flex; flex-direction: column; gap: 8px; padding: 8px 4px; font-weight: 600; }
.scheme-item { cursor: pointer; display: flex; flex-direction: column; gap: 6px; padding: 6px 8px; border-radius: 4px; }
.scheme-item:hover { background: var(--color-fill-1); }
.scheme-item.selected { background: var(--color-fill-2); }
.scheme-item.enabled { border-left: 3px solid var(--color-primary-6); }
.scheme-item.locked .scheme-item__name { color: var(--color-text-3); }
.scheme-item__row { display: flex; align-items: center; gap: 6px; }
.scheme-item__name { font-size: 13px; overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
.scheme-item__actions { display: flex; gap: 6px; }
</style>
