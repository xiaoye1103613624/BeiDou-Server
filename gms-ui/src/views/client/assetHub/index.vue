<template>
  <PageContainer
    :title="$t('menu.client.assetHub')"
    :description="$t('clientAssetHub.page.desc')"
  >
    <ProCard soft>
      <a-alert type="info" class="mb-alert">
        {{ $t('clientAssetHub.hint') }}
      </a-alert>
      <a-descriptions
        v-if="info"
        :column="1"
        size="small"
        class="mb-alert"
        bordered
      >
        <a-descriptions-item :label="$t('clientAssetHub.info.root')">
          {{ info.root || '—' }}
        </a-descriptions-item>
        <a-descriptions-item :label="$t('clientAssetHub.info.providers')">
          <a-space wrap>
            <a-tag
              v-for="p in info.providers || []"
              :key="p.name"
              :color="p.enabled ? 'green' : 'gray'"
            >
              {{ p.name
              }}{{ p.enabled ? '' : ` (${$t('clientAssetHub.off')})` }}
            </a-tag>
          </a-space>
        </a-descriptions-item>
      </a-descriptions>
      <a-space wrap class="bd-page-toolbar">
        <a-button type="text" :loading="infoLoading" @click="reloadInfo">
          {{ $t('clientAssetHub.refreshInfo') }}
        </a-button>
      </a-space>
    </ProCard>

    <!-- 客户端路径：只读展示；唯一维护入口在「客户端路径」页 -->
    <ProCard :title="$t('clientAssetHub.section.path')" class="mt-card" soft>
      <a-alert type="info" class="mb-alert">
        {{ $t('clientAssetHub.path.readonlyHint') }}
      </a-alert>
      <a-descriptions :column="1" size="small" bordered class="mb-alert">
        <a-descriptions-item :label="$t('clientAssetHub.path.current')">
          {{ pathInfo?.resolved || $t('clientAssetHub.info.clientPath.empty') }}
        </a-descriptions-item>
      </a-descriptions>
      <a-space class="bd-page-toolbar">
        <a-button type="outline" @click="goClientPath">
          {{ $t('clientAssetHub.path.goEdit') }}
        </a-button>
      </a-space>
    </ProCard>

    <!-- 资源类型视图：规范 / 客户端目录 / 业务，define same physical store -->
    <ProCard :title="$t('clientAssetHub.section.view')" class="mt-card" soft>
      <a-alert type="info" class="mb-alert">
        {{ $t('clientAssetHub.view.explain') }}
      </a-alert>
      <a-form :model="{ viewMode }" layout="inline" class="bd-page-toolbar">
        <a-form-item :label="$t('clientAssetHub.view.label')">
          <a-radio-group v-model="viewMode" type="button" @change="loadCategories">
            <a-radio value="canonical">
              {{ $t('clientAssetHub.view.canonical') }}
            </a-radio>
            <a-radio value="client">
              {{ $t('clientAssetHub.view.client') }}
            </a-radio>
            <a-radio value="business">
              {{ $t('clientAssetHub.view.business') }}
            </a-radio>
          </a-radio-group>
        </a-form-item>
      </a-form>
      <a-table
        :columns="viewColumns"
        :data="categoryRows"
        :pagination="false"
        row-key="id"
        size="small"
        class="mt-card"
      >
        <template #aliases="{ record }">
          <a-space wrap>
            <a-tag v-for="a in record.aliases" :key="a">{{ a }}</a-tag>
          </a-space>
        </template>
        <template #clientDirs="{ record }">
          <a-space wrap>
            <a-tag v-for="d in record.clientDirs" :key="d" color="blue">
              {{ d }}
            </a-tag>
          </a-space>
        </template>
        <template #businesses="{ record }">
          <a-space wrap>
            <a-tag v-for="b in record.businesses" :key="b" color="green">
              {{ b }}
            </a-tag>
          </a-space>
        </template>
      </a-table>
    </ProCard>

    <!-- 共用资源查询：同一 id 跨业务单份存储的反查 -->
    <ProCard :title="$t('clientAssetHub.section.describe')" class="mt-card" soft>
      <a-alert type="info" class="mb-alert">
        {{ $t('clientAssetHub.describe.hint') }}
      </a-alert>
      <a-form :model="describeForm" layout="inline" class="bd-page-toolbar">
        <a-form-item :label="$t('clientAssetHub.form.category')">
          <a-select v-model="describeForm.category" style="width: 140px">
            <a-option
              v-for="c in canonicalIds"
              :key="c"
              :value="c"
              :label="c"
            />
          </a-select>
        </a-form-item>
        <a-form-item :label="$t('clientAssetHub.describe.objectId')">
          <a-input-number
            v-model="describeForm.objectId"
            :min="0"
            hide-button
          />
        </a-form-item>
        <a-form-item>
          <a-button type="outline" @click="runDescribe">
            {{ $t('clientAssetHub.describe.query') }}
          </a-button>
        </a-form-item>
      </a-form>
      <a-descriptions
        v-if="describeResult"
        :column="1"
        size="small"
        bordered
        class="mt-card"
      >
        <a-descriptions-item :label="$t('clientAssetHub.view.businesses')">
          <a-space wrap>
            <a-tag
              v-for="b in describeResult.businesses"
              :key="b"
              color="green"
            >
              {{ b }}
            </a-tag>
          </a-space>
        </a-descriptions-item>
        <a-descriptions-item :label="$t('clientAssetHub.view.clientDirs')">
          <a-space wrap>
            <a-tag
              v-for="d in describeResult.clientDirs"
              :key="d"
              color="blue"
            >
              {{ d }}
            </a-tag>
          </a-space>
        </a-descriptions-item>
        <a-descriptions-item :label="$t('clientAssetHub.describe.local')">
          <a-tag :color="describeResult.localExists ? 'green' : 'red'">
            {{
              describeResult.localExists
                ? $t('clientAssetHub.describe.yes')
                : $t('clientAssetHub.describe.no')
            }}
          </a-tag>
          <span class="ml-text">{{ describeResult.url }}</span>
        </a-descriptions-item>
      </a-descriptions>
    </ProCard>

    <ProCard :title="$t('clientAssetHub.section.ensure')" class="mt-card">
      <a-form :model="form" layout="inline" class="bd-page-toolbar">
        <a-form-item :label="$t('clientAssetHub.form.category')">
          <a-select v-model="form.category" style="width: 140px">
            <a-option
              v-for="c in canonicalIds"
              :key="c"
              :value="c"
              :label="c"
            />
          </a-select>
        </a-form-item>
        <a-form-item :label="$t('clientAssetHub.form.idFrom')">
          <a-input-number v-model="form.idFrom" :min="0" hide-button />
        </a-form-item>
        <a-form-item :label="$t('clientAssetHub.form.idTo')">
          <a-input-number v-model="form.idTo" :min="0" hide-button />
        </a-form-item>
        <a-form-item>
          <a-checkbox v-model="form.fromCatalog">
            {{ $t('clientAssetHub.form.fromCatalog') }}
          </a-checkbox>
        </a-form-item>
        <a-form-item v-if="form.fromCatalog" :label="$t('clientAssetHub.form.limit')">
          <a-input-number v-model="form.limit" :min="100" :max="20000" :step="1000" hide-button />
        </a-form-item>
      </a-form>
      <a-alert type="info" class="mb-alert">
        {{ $t('clientAssetHub.form.catalogHint') }}
      </a-alert>
      <a-space wrap class="bd-page-toolbar">
        <a-button
          type="primary"
          :loading="ensuringMissing"
          @click="runEnsure(false)"
        >
          {{ $t('clientAssetHub.ensureMissing') }}
        </a-button>
        <a-button :loading="ensuringForce" @click="runEnsure(true)">
          {{ $t('clientAssetHub.ensureForce') }}
        </a-button>
      </a-space>
      <a-alert v-if="lastSummary" type="success" class="bd-page-toolbar">
        {{ lastSummary }}
      </a-alert>
    </ProCard>
  </PageContainer>
</template>

<script lang="ts" setup>
  import { computed, onMounted, reactive, ref } from 'vue';
  import { Message, Modal } from '@arco-design/web-vue';
  import { useI18n } from 'vue-i18n';
  import {
    ensureAssets,
    getAssetInfo,
    getEnsureStatus,
    type AssetInfoResult,
    type AssetEnsureStatusResult,
  } from '@/api/asset';
  import { bumpIconVersion } from '@/utils/mapleStoryAPI';
  import {
    getResourceCategories,
    getResourceInfo,
    getResourcePath,
    describeResource,
    type ResourceCategoryView,
    type ResourceDescribeResult,
  } from '@/api/resource';
  import { useRouter } from 'vue-router';

  const { t } = useI18n();
  const router = useRouter();

  const info = ref<AssetInfoResult | null>(null);
  const infoLoading = ref(false);
  const ensuringMissing = ref(false);
  const ensuringForce = ref(false);
  const lastSummary = ref('');

  const pathInfo = ref<Record<string, unknown> | null>(null);

  const viewMode = ref<'canonical' | 'client' | 'business'>('canonical');
  const categoryRows = ref<ResourceCategoryView[]>([]);
  const canonicalIds = computed(() =>
    categoryRows.value.length
      ? categoryRows.value.map((r) => r.id)
      : ['item', 'mob', 'npc', 'skill', 'map', 'quest']
  );

  const viewColumns = computed(() => [
    {
      title: t('clientAssetHub.section.view'),
      dataIndex: 'id',
      key: 'id',
    },
    {
      title: t('clientAssetHub.view.label'),
      dataIndex: 'label',
      key: 'label',
    },
    {
      title: t('clientAssetHub.view.aliases'),
      dataIndex: 'aliases',
      key: 'aliases',
      slotName: 'aliases',
    },
    {
      title: t('clientAssetHub.view.clientDirs'),
      dataIndex: 'clientDirs',
      key: 'clientDirs',
      slotName: 'clientDirs',
    },
    {
      title: t('clientAssetHub.view.businesses'),
      dataIndex: 'businesses',
      key: 'businesses',
      slotName: 'businesses',
    },
  ]);

  const describeForm = reactive({ category: 'item', objectId: undefined as number | undefined });
  const describeResult = ref<ResourceDescribeResult | null>(null);

  const form = reactive({
    category: 'item',
    idFrom: undefined as number | undefined,
    idTo: undefined as number | undefined,
    fromCatalog: true,
    limit: 5000 as number,
  });

  const reloadInfo = async () => {
    infoLoading.value = true;
    try {
      const res = await getAssetInfo();
      info.value = res.data as unknown as AssetInfoResult;
      await getResourceInfo();
    } catch {
      info.value = null;
    } finally {
      infoLoading.value = false;
    }
  };

  const loadPath = async () => {
    try {
      const res = await getResourcePath();
      pathInfo.value = res.data as unknown as Record<string, unknown>;
    } catch {
      pathInfo.value = null;
    }
  };

  const goClientPath = () => {
    router.push({ name: 'ClientPath' });
  };

  const loadCategories = async () => {
    try {
      const res = await getResourceCategories(viewMode.value);
      categoryRows.value = (res.data as unknown as ResourceCategoryView[]) || [];
    } catch {
      categoryRows.value = [];
    }
  };

  const runDescribe = async () => {
    if (!describeForm.objectId || describeForm.objectId <= 0) {
      Message.warning(t('clientAssetHub.msg.needTarget'));
      return;
    }
    try {
      const res = await describeResource(
        describeForm.category,
        describeForm.objectId
      );
      describeResult.value = res.data as unknown as ResourceDescribeResult;
    } catch {
      Message.error(t('clientAssetHub.msg.fail'));
    }
  };

  const runEnsure = (force: boolean) => {
    const hasRange =
      form.idFrom != null &&
      form.idFrom > 0 &&
      form.idTo != null &&
      form.idTo > 0;
    if (!hasRange && !form.fromCatalog) {
      Message.warning(t('clientAssetHub.msg.needTarget'));
      return;
    }
    Modal.confirm({
      title: force
        ? t('clientAssetHub.ensureForce.confirm')
        : t('clientAssetHub.ensureMissing.confirm'),
      content: t('clientAssetHub.ensure.hint'),
      onOk: async () => {
        const loadingRef = force ? ensuringForce : ensuringMissing;
        loadingRef.value = true;
        lastSummary.value = t('clientAssetHub.task.submitted');
        try {
          const res = await ensureAssets({
            category: form.category,
            idFrom: hasRange ? form.idFrom : undefined,
            idTo: hasRange ? form.idTo : undefined,
            fromCatalog: !hasRange && form.fromCatalog,
            limit: !hasRange && form.fromCatalog ? form.limit : undefined,
            force,
          });
          const taskId = (res.data as unknown as { taskId: string }).taskId;
          if (!taskId) {
            throw new Error('no taskId');
          }
          // 轮询任务进度，完成/失败后展示汇总。
          for (;;) {
            await new Promise((r) => setTimeout(r, 1500));
            const s = await getEnsureStatus(taskId);
            const st = s.data as unknown as AssetEnsureStatusResult;
            if (st.status === 'RUNNING') {
              lastSummary.value = t('clientAssetHub.task.running', {
                done: st.done ?? 0,
                total: st.total ?? 0,
              });
              continue;
            }
            if (st.status === 'FAILED') {
              lastSummary.value = t('clientAssetHub.task.failed', { message: st.message || '' });
              Message.error(t('clientAssetHub.msg.fail'));
              break;
            }
            const data = st.result;
            if (data) {
              lastSummary.value = t('clientAssetHub.summary', {
                requested: data.requested ?? 0,
                cached: data.cached ?? 0,
                skipped: data.skipped ?? 0,
                failed: data.failed ?? 0,
                backfilled: data.iconUrlBackfilled ?? 0,
                seconds: Math.round((data.durationMs ?? 0) / 1000),
              });
              Message.success(t('clientAssetHub.msg.done'));
              // 强制刷新成功后递增全局图标版本：所有展示页图标 URL 加 ?v= 绕过 1 年 immutable 缓存。
              // 仅补齐缺失（force=false）不递增，避免无谓失效缓存。
              if (force) {
                bumpIconVersion();
              }
              await reloadInfo();
            }
            break;
          }
        } catch {
          Message.error(t('clientAssetHub.msg.fail'));
        } finally {
          loadingRef.value = false;
        }
      },
    });
  };

  onMounted(() => {
    reloadInfo();
    loadPath();
    loadCategories();
  });
</script>

<style lang="less" scoped>
  .mb-alert {
    margin-bottom: 12px;
  }

  .mt-card {
    margin-top: 12px;
  }

  .ml-text {
    margin-left: 8px;
  }
</style>
