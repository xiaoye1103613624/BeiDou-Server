<template>
  <div class="container">
    <Breadcrumb />
    <a-card class="general-card" :title="$t('menu.game.lowCodeScript')">
      <!-- 工具条 -->
      <a-space wrap :size="10" style="margin-bottom: 12px">
        <a-select v-model="form.kind" :style="{ width: '120px' }" @change="onKindChange">
          <a-option value="npc">NPC 对话</a-option>
          <a-option value="quest">Quest 任务</a-option>
          <a-option value="reactor">Reactor 反应堆</a-option>
          <a-option value="event">Event 活动</a-option>
        </a-select>
        <a-input v-model="form.targetKey" :style="{ width: '140px' }" :placeholder="$t('lowcode.targetKey')" />
        <a-button type="primary" @click="onPreview">{{ $t('lowcode.preview') }}</a-button>
        <a-button type="primary" status="success" @click="onDeploy">{{ $t('lowcode.deploy') }}</a-button>
        <a-button status="warning" @click="onReload">{{ $t('lowcode.reload') }}</a-button>
        <a-divider direction="vertical" />
        <a-button size="small" @click="openCreate">{{ $t('lowcode.create') }}</a-button>
        <a-button size="small" @click="openSaveAs" :disabled="!loadedScript">{{ $t('lowcode.saveAs') }}</a-button>
        <a-button size="small" status="danger" @click="onDelete" :disabled="!loadedScript">{{ $t('lowcode.delete') }}</a-button>
        <a-divider direction="vertical" />
        <a-button size="small" @click="exportJson">{{ $t('lowcode.exportJson') }}</a-button>
        <a-button size="small" @click="triggerImport">{{ $t('lowcode.importJson') }}</a-button>
        <input ref="importInput" type="file" accept="application/json,.json" style="display:none" @change="onImportJson" />
        <a-tag color="gray">{{ $t('lowcode.hash') }}: {{ currentHash ? currentHash.slice(0, 8) : '—' }}</a-tag>
      </a-space>

      <a-layout class="lc-layout">
        <!-- 左侧：脚本目录树（自带脚本） -->
        <a-layout-sider class="lc-tree-sider">
          <div class="lc-panel-title">{{ $t('lowcode.scriptTree') }}</div>
          <div class="lc-tree-tip">scripts-zh-CN / 目录 · 点 .js 加载并预览</div>
          <a-tree
            :data="treeData"
            :block-node="true"
            size="mini"
            @select="onTreeSelect"
            @load-more="onTreeLoadMore"
          >
            <template #switcher-icon><IconDown /></template>
            <template #title="node">
              <span :class="{ 'lc-tree-file': node.isLeaf }">{{ node.title }}</span>
            </template>
          </a-tree>
        </a-layout-sider>

        <!-- 中左：节点列表 -->
        <a-layout-sider class="lc-sider">
          <div class="lc-panel-title">{{ $t('lowcode.nodes') }}</div>
          <div class="lc-tree-tip">{{ loadedScript ? loadedScript : '新脚本（未关联文件）' }}</div>
          <div class="lc-node-scroll">
            <div
              v-for="n in flow.nodes"
              :key="n.id"
              class="lc-node-item"
              :class="{ active: selectedNodeId === n.id }"
              @click="selectNode(n.id)"
            >
              <a-tag :color="typeColor(n.type)" size="small">{{ n.type }}</a-tag>
              <span class="lc-node-id">{{ n.id }}</span>
            </div>
          </div>
          <a-divider style="margin: 10px 0" />
          <a-select v-model="newNodeType" :style="{ width: '100%' }" size="small">
            <a-option v-for="t in nodeTypes" :key="t" :value="t">{{ t }}</a-option>
          </a-select>
          <a-button long size="small" style="margin-top: 6px" @click="addNode">{{ $t('lowcode.addNode') }}</a-button>
          <a-button long size="small" status="danger" style="margin-top: 4px" @click="removeNode"
            :disabled="!selectedNodeId">{{ $t('lowcode.deleteNode') }}</a-button>
        </a-layout-sider>

        <!-- 中间：属性 / 生成JS / 原始脚本 -->
        <a-layout-content class="lc-content">
          <a-tabs default-active-key="props">
            <a-tab-pane key="props" :title="$t('lowcode.props')">
              <div v-if="selectedNode" class="lc-props">
                <a-form :model="selectedNode" layout="vertical" size="small">
                  <a-form-item :label="$t('lowcode.nodeId')">
                    <a-input v-model="selectedNode.id" size="small" />
                  </a-form-item>
                  <a-form-item :label="$t('lowcode.text')">
                    <a-textarea v-model="selectedNode.text" :auto-size="{ minRows: 3, maxRows: 8 }" allow-clear
                      :placeholder="$t('lowcode.textHint')" />
                  </a-form-item>
                  <a-form-item v-if="selectedNode.type === 'showText'" :label="$t('lowcode.method')">
                    <a-select v-model="selectedNode.method" size="small" :style="{ width: '180px' }">
                      <a-option v-for="m in methods" :key="m" :value="m">{{ m }}</a-option>
                    </a-select>
                    <a-checkbox v-model="selectedNode.nextLevel" style="margin-left: 12px">nextLevel 路由</a-checkbox>
                  </a-form-item>
                  <a-form-item v-if="selectedNode.type === 'showMenu'" :label="$t('lowcode.options')">
                    <div v-for="(o, i) in selectedNode.options || []" :key="i" class="lc-option-row">
                      <a-input-number v-model="o.selection" size="small" :style="{ width: '70px' }" :min="0" />
                      <a-input v-model="o.label" size="small" :placeholder="$t('lowcode.optionLabel')" />
                      <a-input v-model="o.next" size="small" :placeholder="$t('lowcode.optionNext')" :style="{ width: '100px' }" />
                      <a-button size="small" status="danger" @click="selectedNode.options!.splice(i, 1)">×</a-button>
                    </div>
                    <a-button size="small" @click="addOption">+ {{ $t('lowcode.addOption') }}</a-button>
                  </a-form-item>
                  <a-form-item v-if="selectedNode.type === 'showYesNo'" :label="$t('lowcode.branches')">
                    <a-space>
                      <a-input v-model="selectedNode.yesNext" size="small" placeholder="yesNext 节点id" :style="{ width: '130px' }" />
                      <a-input v-model="selectedNode.noNext" size="small" placeholder="noNext 节点id" :style="{ width: '130px' }" />
                    </a-space>
                  </a-form-item>
                  <a-form-item v-if="selectedNode.type === 'input'" :label="$t('lowcode.var')">
                    <a-input v-model="selectedNode.var" size="small" :style="{ width: '130px' }" />
                    <a-checkbox v-model="selectedNode.numeric" style="margin-left: 12px">数字输入</a-checkbox>
                  </a-form-item>
                  <a-form-item v-if="selectedNode.type === 'action'" :label="$t('lowcode.statements')">
                    <a-textarea :model-value="(selectedNode.statements || []).join('\n')"
                      @update:model-value="onStatementsChange"
                      :auto-size="{ minRows: 3, maxRows: 10 }" placeholder="cm.gainMeso(-1000);&#10;cm.warp(104000000);" />
                    <div class="lc-hint">{{ $t('lowcode.sanitizerHint') }}</div>
                  </a-form-item>
                  <a-form-item v-if="selectedNode.type === 'condition'" :label="$t('lowcode.expression')">
                    <a-input v-model="selectedNode.expression" size="small" placeholder="cm.getLevel() >= 30" />
                    <a-space style="margin-top: 6px">
                      <a-input v-model="selectedNode.trueNext" size="small" placeholder="trueNext" :style="{ width: '120px' }" />
                      <a-input v-model="selectedNode.falseNext" size="small" placeholder="falseNext" :style="{ width: '120px' }" />
                    </a-space>
                  </a-form-item>
                  <a-form-item v-if="selectedNode.type !== 'end'" :label="$t('lowcode.next')">
                    <a-input v-model="selectedNode.next" size="small" :style="{ width: '160px' }" placeholder="下一节点 id" />
                  </a-form-item>
                  <a-form-item v-if="selectedNode.type === 'end'" :label="$t('lowcode.endMethod')">
                    <a-select v-model="selectedNode.endMethod" size="small" :style="{ width: '140px' }">
                      <a-option value="dispose">dispose</a-option>
                      <a-option value="ok">sendOk + dispose</a-option>
                    </a-select>
                  </a-form-item>
                </a-form>
              </div>
              <a-empty v-else :description="$t('lowcode.selectNode')" />
            </a-tab-pane>
            <a-tab-pane key="js" :title="$t('lowcode.generatedJs')">
              <pre class="lc-js">{{ generatedJs || $t('lowcode.previewFirst') }}</pre>
            </a-tab-pane>
            <a-tab-pane key="source" :title="$t('lowcode.source')">
              <div v-if="parseWarnings.length" class="lc-warn">
                <div v-for="(w, i) in parseWarnings" :key="i">⚠ {{ w }}</div>
              </div>
              <pre class="lc-js">{{ rawSource || $t('lowcode.noSource') }}</pre>
            </a-tab-pane>
          </a-tabs>
        </a-layout-content>

        <!-- 右侧：Web 模拟客户端对话窗 -->
        <a-layout-sider class="lc-preview-sider">
          <div class="lc-panel-title">{{ $t('lowcode.livePreview') }}</div>
          <div class="lc-preview-tip">{{ $t('lowcode.previewTip') }}</div>
          <NpcTalkPreview
            :npc-id="flow.targetKey"
            :type="dialogState.type"
            :text="dialogState.text"
            :speaker="dialogState.speaker"
            :prev="dialogState.prev"
            :next="dialogState.next"
            @action="onDialogAction"
          />
          <a-divider style="margin: 6px 0" />
          <a-space direction="vertical" :size="6" style="width: 100%">
            <a-button long size="small" @click="playFromEntry">▶ {{ $t('lowcode.play') }}</a-button>
            <a-button long size="small" @click="resetDialog">{{ $t('lowcode.reset') }}</a-button>
          </a-space>
          <div class="lc-path">{{ $t('lowcode.currentPath') }}: {{ resolvedPath }}</div>
        </a-layout-sider>
      </a-layout>

      <a-alert v-if="deployMessage" :type="deployOk ? 'success' : 'error'" :message="deployMessage" show-icon
        style="margin-top: 12px" />
    </a-card>

    <!-- 新建 / 另存为 弹窗 -->
    <a-modal v-model:visible="nameModal" :title="modalMode === 'create' ? $t('lowcode.create') : $t('lowcode.saveAs')"
      @ok="onNameConfirm" :confirm-loading="modalLoading">
      <a-form :model="{ fileName: modalFileName }" layout="vertical">
        <a-form-item :label="$t('lowcode.fileName')" field="fileName">
          <a-input v-model="modalFileName" placeholder="例如 9000999.js" />
        </a-form-item>
      </a-form>
    </a-modal>
  </div>
</template>

<script lang="ts" setup>
import { computed, reactive, ref, onMounted } from 'vue';
import { Message, Modal } from '@arco-design/web-vue';
import { IconDown } from '@arco-design/web-vue/es/icon';
import type { TreeNodeData } from '@arco-design/web-vue/es/tree/interface';
import NpcTalkPreview from './NpcTalkPreview.vue';
import {
  EMPTY_FLOW, previewFlow, deployFlow, reloadScript, readScriptHash,
  scriptTree, readScriptFile, parseScript, saveAsScript, createScript, deleteScript,
  type FlowModel, type FlowNode, type DeployResult,
} from '@/api/lowCodeScript';

const flow = reactive<FlowModel>(JSON.parse(JSON.stringify(EMPTY_FLOW)));
const form = reactive({ kind: flow.kind, targetKey: flow.targetKey });
const selectedNodeId = ref<string>('n_start');
const newNodeType = ref<FlowNode['type']>('showText');
const generatedJs = ref('');
const rawSource = ref('');
const parseWarnings = ref<string[]>([]);
const currentHash = ref('');
const deployMessage = ref('');
const deployOk = ref(true);
const nodeTypes: FlowNode['type'][] = ['showText', 'showMenu', 'showYesNo', 'input', 'action', 'condition', 'end'];
const methods = ['sendNext', 'sendOk', 'sendNextPrev', 'sendSimple'];

// 目录树
const treeData = ref<TreeNodeData[]>([]);
const loadedScript = ref('');    // 当前关联的相对路径 + 文件名描述
const loadKey = ref('');         // 当前文件 tree key（供 hash/删除/另存）

// 弹窗
const nameModal = ref(false);
const modalMode = ref<'create' | 'saveAs'>('create');
const modalFileName = ref('');
const modalLoading = ref(false);
const importInput = ref<HTMLInputElement>();

const selectedNode = computed(() => flow.nodes.find(n => n.id === selectedNodeId.value));
const resolvedPath = computed(() => loadedScript.value || `scripts-zh-CN/${form.kind}/${form.targetKey || 'custom'}.js`);

const dialogState = reactive({ type: 0, text: '', speaker: 0, prev: false, next: false });
let playNodeId = '';

function typeColor(t: string) {
  return ({ showText: 'arcoblue', showMenu: 'purple', showYesNo: 'orange', input: 'cyan', action: 'green', condition: 'red', end: 'gray' } as Record<string, string>)[t] || 'gray';
}
function selectNode(id: string) {
  selectedNodeId.value = id;
  renderNodeToDialog(flow.nodes.find(n => n.id === id));
}
function onKindChange() { flow.kind = form.kind as FlowModel['kind']; }
function addNode() {
  let i = flow.nodes.length + 1;
  let id = `n_${i}`;
  while (flow.nodes.some(n => n.id === id)) id = `n_${++i}`;
  const n: FlowNode = { id, type: newNodeType.value, text: '', next: '' };
  if (newNodeType.value === 'showMenu') n.options = [];
  if (newNodeType.value === 'action') n.statements = [];
  if (newNodeType.value === 'end') n.endMethod = 'dispose';
  flow.nodes.push(n);
  selectNode(id);
}
function removeNode() {
  const i = flow.nodes.findIndex(n => n.id === selectedNodeId.value);
  if (i < 0) return;
  flow.nodes.splice(i, 1);
  selectedNodeId.value = flow.nodes[0]?.id || '';
}
function onStatementsChange(v: string | number | boolean | undefined | null) {
  const node = selectedNode.value;
  if (node) node.statements = String(v ?? '').split('\n').filter(x => x.trim());
}
function addOption() {
  if (!selectedNode.value) return;
  selectedNode.value.options = selectedNode.value.options || [];
  const sel = selectedNode.value.options.length;
  selectedNode.value.options.push({ label: `选项${sel}`, next: '', selection: sel });
}
function renderNodeToDialog(n?: FlowNode) {
  if (!n) return;
  playNodeId = n.id;
  dialogState.text = n.text || n.prompt || '';
  dialogState.speaker = n.speaker || 0;
  dialogState.prev = false;
  dialogState.next = false;
  switch (n.type) {
    case 'showText': dialogState.type = 0; dialogState.next = n.method !== 'sendOk'; break;
    case 'showMenu': dialogState.type = 4; break;
    case 'showYesNo': dialogState.type = 1; break;
    case 'input': dialogState.type = n.numeric ? 3 : 2; break;
    case 'end': dialogState.type = 0; dialogState.next = false; break;
    default: dialogState.type = 0; dialogState.next = false;
  }
}
function playFromEntry() {
  const start = flow.nodes.find(n => n.id === flow.entry) || flow.nodes[0];
  renderNodeToDialog(start);
}
function resetDialog() {
  dialogState.type = 0; dialogState.text = ''; dialogState.speaker = 0; dialogState.prev = false; dialogState.next = false;
  playNodeId = '';
}
function onDialogAction(mode: number, selection: number) {
  const n = flow.nodes.find(x => x.id === playNodeId);
  if (!n) return;
  if (mode === -1) { resetDialog(); return; }
  let nextId = '';
  if (n.type === 'showMenu') nextId = (n.options || []).find(o => o.selection === selection)?.next || '';
  else if (n.type === 'showYesNo') nextId = mode === 1 ? n.yesNext! : n.noNext!;
  else nextId = n.next!;
  const target = flow.nodes.find(x => x.id === nextId);
  if (target) { selectedNodeId.value = target.id; renderNodeToDialog(target); }
  else { Message.info('该分支无后继节点'); resetDialog(); }
}

// ---------- 目录树：定位 scripts-zh-CN 并递归展开 ----------
async function findScriptsRoot(): Promise<{ key: string } | null> {
  // 根 tree 的 key 是索引字符串；遍历找到 title=scripts-zh-CN 的节点
  const res = await scriptTree('');
  treeData.value = res.data?.data || [];
  return treeData.value.find(n => String(n.title) === 'scripts-zh-CN') as { key: string } | undefined || null;
}
async function onTreeLoadMore(node: TreeNodeData) {
  const res = await scriptTree(String(node.key));
  node.children = res.data?.data || [];
}
async function onTreeSelect(keys: (string | number)[], event: any) {
  const node = event.node as TreeNodeData;
  if (!node.isLeaf) {
    if (!node.children) await onTreeLoadMore(node);
    return;
  }
  const title = String(node.title);
  if (!title.endsWith('.js')) { Message.info('请选择 .js 脚本'); return; }
  loadKey.value = String(node.key);
  // 反向解析为 FlowModel（尽力提取字面量对话）
  try {
    const res = await parseScript(String(node.key), title);
    const data = res.data?.data;
    if (data?.flow) {
      const f = data.flow as FlowModel;
      Object.assign(flow, f);
      form.kind = f.kind;
      form.targetKey = f.targetKey;
      selectedNodeId.value = f.nodes[0]?.id || '';
      rawSource.value = data.source || '';
      parseWarnings.value = data.warnings || [];
      loadedScript.value = `${resolvedDir(f.kind)}/${title}`;
      generatedJs.value = '';
      renderNodeToDialog(f.nodes.find(n => n.id === f.entry));
      await refreshHash(loadedScript.value);
      Message.success(`已加载 ${title}（${f.nodes.length} 节点）`);
    }
  } catch (e: any) {
    // 反向解析失败时退回读取原文，至少能看
    try {
      const raw = await readScriptFile(String(node.key), title);
      rawSource.value = raw.data?.data || '';
      loadedScript.value = `${resolvedDir(form.kind)}/${title}`;
      Message.warning('反向解析失败，已载入原文，请到“原始脚本”Tab 查看');
    } catch (e2: any) { Message.error('加载失败: ' + (e?.response?.data?.message || e?.message)); }
  }
}
function resolvedDir(kind: string) {
  return `scripts-zh-CN/${kind}`;
}

// ---------- 文件操作 ----------
function openCreate() {
  modalMode.value = 'create'; modalFileName.value = '9000999.js'; nameModal.value = true;
}
function openSaveAs() {
  modalMode.value = 'saveAs';
  modalFileName.value = form.targetKey + '.js';
  nameModal.value = true;
}
async function onNameConfirm() {
  if (!modalFileName.value.endsWith('.js')) { Message.error('文件名须以 .js 结尾'); return; }
  modalLoading.value = true;
  try {
    if (modalMode.value === 'create') {
      const res = await createScript({ fileName: modalFileName.value, kind: form.kind });
      Message.success('已新建: ' + (res.data?.data?.path || modalFileName.value));
    } else {
      const res = await saveAsScript({
        sourceKey: loadKey.value, sourceTitle: loadedScript.value.split('/').pop() || '',
        newName: modalFileName.value, content: generatedJs.value || rawSource.value, kind: form.kind,
      });
      Message.success('已另存为: ' + (res.data?.data?.path || modalFileName.value));
    }
    nameModal.value = false;
    await findScriptsRoot();
  } catch (e: any) { Message.error('操作失败: ' + (e?.response?.data?.message || e?.message)); }
  finally { modalLoading.value = false; }
}
async function onDelete() {
  if (!loadKey.value) { Message.warning('请先从目录树加载一个脚本'); return; }
  const key = loadKey.value;
  const title = loadedScript.value.split('/').pop() || '';
  Modal.confirm({
    title: '删除脚本',
    content: `确认删除 ${title}？（会先备份到 backups/lowcode，并从 git 记录）`,
    onOk: async () => {
      try {
        await deleteScript({ currentKey: key, title });
        Message.success('已删除并从 git 记录');
        loadKey.value = ''; loadedScript.value = ''; rawSource.value = '';
        await findScriptsRoot();
      } catch (e: any) { Message.error('删除失败: ' + (e?.response?.data?.message || e?.message)); }
    },
  });
}
function exportJson() {
  const blob = new Blob([JSON.stringify(modelPayload(), null, 2)], { type: 'application/json' });
  const a = document.createElement('a');
  a.href = URL.createObjectURL(blob);
  a.download = (form.targetKey || 'flow') + '.flow.json';
  a.click();
  URL.revokeObjectURL(a.href);
}
function triggerImport() { importInput.value?.click(); }
function onImportJson(e: Event) {
  const file = (e.target as HTMLInputElement).files?.[0];
  if (!file) return;
  const reader = new FileReader();
  reader.onload = () => {
    try {
      const f = JSON.parse(String(reader.result)) as FlowModel;
      Object.assign(flow, f);
      form.kind = f.kind; form.targetKey = f.targetKey;
      selectedNodeId.value = f.nodes[0]?.id || '';
      rawSource.value = ''; parseWarnings.value = [];
      loadedScript.value = ''; loadKey.value = '';
      Message.success('已导入模型');
    } catch (err) { Message.error('JSON 解析失败'); }
  };
  reader.readAsText(file);
}

// ---------- 原有部署/预览/热更 ----------
function modelPayload() {
  flow.kind = form.kind as FlowModel['kind'];
  flow.targetKey = form.targetKey;
  return JSON.parse(JSON.stringify(flow)) as FlowModel;
}
async function onPreview() {
  try {
    const res = await previewFlow(modelPayload());
    generatedJs.value = res.data?.data?.generatedJs || '';
    Message.success('已生成 JS 预览');
    renderNodeToDialog(flow.nodes.find(n => n.id === flow.entry));
  } catch (e: any) { Message.error('预览失败: ' + (e?.response?.data?.message || e?.message)); }
}
async function refreshHash(path: string) {
  try {
    const res = await readScriptHash(path);
    currentHash.value = res.data?.data?.hash || '';
  } catch (e) { currentHash.value = ''; }
}
async function onDeploy() {
  deployMessage.value = '';
  try {
    const res = await deployFlow({
      source: 'model', model: modelPayload(), scriptType: form.kind,
      path: resolvedPath.value, expectedHash: currentHash.value || undefined,
      previewOnly: false, reloadAfter: true,
    });
    const r = res.data?.data as DeployResult;
    deployOk.value = !!r?.deployed;
    deployMessage.value = r?.deployed
      ? `部署成功：${r.targetPath}（${r.previousHash.slice(0, 8)}→${r.newHash.slice(0, 8)}），备份 ${r.backupPath}，git ${r.gitCommit}，策略=${r.strategy}`
      : '部署未完成';
    generatedJs.value = r?.generatedJs || generatedJs.value;
    await refreshHash(resolvedPath.value);
    if ((r?.warnings || []).length) Message.warning(r!.warnings.join('; '));
  } catch (e: any) { deployOk.value = false; deployMessage.value = '部署失败: ' + (e?.response?.data?.message || e?.message); }
}
async function onReload() {
  try {
    await reloadScript(form.kind);
    Message.success(form.kind === 'npc' || form.kind === 'quest'
      ? '已标记 reload：NPC/Quest 将在下次对话时生效' : '已热重载脚本缓存');
  } catch (e: any) { Message.error('reload 失败: ' + (e?.response?.data?.message || e?.message)); }
}

onMounted(() => { findScriptsRoot().catch(() => {}); });
</script>

<script lang="ts">
export default { name: 'LowCodeScript', components: { IconDown } };
</script>

<style scoped>
.lc-layout { min-height: 620px; background: #fff; }
.lc-tree-sider { width: 220px; min-width: 220px; padding: 10px; border-right: 1px solid #e5e6eb; overflow: auto; max-height: 700px; }
.lc-sider { width: 210px; min-width: 210px; padding: 10px; border-right: 1px solid #e5e6eb; }
.lc-preview-sider { width: 480px; min-width: 480px; padding: 10px; border-left: 1px solid #e5e6eb; background: #fafafa; }
.lc-content { padding: 10px 16px; min-width: 340px; }
.lc-panel-title { font-weight: 600; margin-bottom: 6px; }
.lc-tree-tip { font-size: 11px; color: #86909c; margin-bottom: 6px; word-break: break-all; }
.lc-tree-file { color: #2b6cff; }
.lc-node-scroll { max-height: 420px; overflow: auto; }
.lc-node-item { display: flex; align-items: center; gap: 6px; padding: 4px 6px; border-radius: 4px; cursor: pointer; }
.lc-node-item:hover { background: #f2f3f5; }
.lc-node-item.active { background: #e8f3ff; outline: 1px solid #94bfff; }
.lc-node-id { font-size: 12px; font-family: monospace; }
.lc-props { max-width: 480px; }
.lc-option-row { display: flex; gap: 4px; align-items: center; margin-bottom: 4px; }
.lc-hint { font-size: 11px; color: #86909c; margin-top: 4px; }
.lc-js { background: #1e1e1e; color: #d4d4d4; padding: 12px; border-radius: 4px; font-size: 12px; max-height: 560px; overflow: auto; white-space: pre-wrap; }
.lc-path { font-size: 11px; color: #86909c; word-break: break-all; margin-top: 8px; }
.lc-warn { background: #fff7e8; border: 1px solid #ffd591; color: #ad6800; padding: 8px; font-size: 12px; border-radius: 4px; margin-bottom: 8px; }
</style>
