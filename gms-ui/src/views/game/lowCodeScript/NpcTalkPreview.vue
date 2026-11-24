<template>
  <div class="npc-talk-stage">
    <div class="npc-talk-window">
      <!-- 顶部名牌：复刻 UINpcTalk.cpp:112 nametag + :215 name -->
      <div class="nt-namebar">
        <span class="nt-name">#p{{ npcId }}#</span>
      </div>
      <div class="nt-body">
        <!-- 立绘占位：真客户端为 Npc/<id>.img/stand/0 (UINpcTalk.cpp:1368)，Web 用色块占位并如实标注 -->
        <div class="nt-avatar" :class="{ 'nt-avatar-right': avatarSide }">
          <div class="nt-avatar-photo">NPC<br />{{ npcId }}</div>
        </div>
        <div class="nt-text-area" :class="{ 'nt-text-shift': avatarSide }">
          <!-- 正文：# 标记由渲染函数复刻客户端 GraphicsGL.cpp:1035-1277 / UINpcTalk.cpp:870-1120 -->
          <div class="nt-text" v-html="renderedText"></div>
          <!-- 菜单选项：复刻 UINpcTalk.cpp:1138-1240 strip_simple_choices / SimpleChoice -->
          <div v-if="type === 4" class="nt-menu">
            <div
              v-for="opt in menuOptions"
              :key="opt.selection"
              class="nt-menu-item"
              :class="{ active: selected === opt.selection }"
              @click="selected = opt.selection"
            >
              {{ opt.label }}
            </div>
          </div>
          <!-- 输入框：msgType 2=GetText / 3=GetNumber -->
          <div v-if="type === 2 || type === 3" class="nt-input-wrap">
            <input class="nt-input" v-model="inputValue" :type="type === 3 ? 'number' : 'text'" />
          </div>
        </div>
      </div>
      <!-- 按钮区：style/endBytes 决定组合，复刻 UINpcTalk.cpp:835-868 resolve_say_style + :1498-1604 -->
      <div class="nt-buttons">
        <a-button v-if="showPrev" size="small" @click="emitAction(0)">上一个</a-button>
        <a-button v-if="type === 1" size="small" type="primary" @click="emitAction(1)">是 (Yes)</a-button>
        <a-button v-if="type === 1" size="small" @click="emitAction(0)">否 (No)</a-button>
        <a-button v-if="type === 12" size="small" type="primary" @click="emitAction(1)">接受</a-button>
        <a-button v-if="type === 12" size="small" @click="emitAction(0)">拒绝</a-button>
        <a-button v-if="type === 4" size="small" type="primary" :disabled="selected === null" @click="chooseMenu">确定</a-button>
        <a-button v-if="(type === 2 || type === 3)" size="small" type="primary" @click="emitAction(1)">确定</a-button>
        <a-button v-if="type === 0 && showNext" size="small" type="primary" @click="emitAction(1)">下一个</a-button>
        <a-button v-if="type === 0 && !showNext" size="small" type="primary" @click="emitAction(1)">确定 (OK)</a-button>
        <a-button v-if="type === 0" size="small" @click="emitAction(-1)">关闭</a-button>
      </div>
    </div>
    <div class="nt-disclaimer">
      Web 仿真窗 · 复刻 msgType/按钮/#标记语义 · 非真实客户端像素（立绘/字体/UtilDlgEx 贴图为占位）
    </div>
  </div>
</template>

<script lang="ts" setup>
import { computed, ref, watch } from 'vue';

/**
 * Web 模拟客户端 NPC 对话窗。
 * 语义来源（行号级）：
 *  - 类型码 msgType：服务端 PacketCreator.java:3554-3563；客户端 NpcInteractionHandlers.cpp:91-365
 *    0=Say,1=YesNo,2=GetText,3=GetNumber,4=Simple,12=AcceptDecline
 *  - 按钮组合由 endBytes(style) 派生：UINpcTalk.cpp:835-868 resolve_say_style
 *  - # 标记解析：数据类 UINpcTalk.cpp:870-1120；样式/颜色 GraphicsGL.cpp:1035-1277
 *  - 菜单 #L<n>#label#l：UINpcTalk.cpp:1138-1240
 */
const props = defineProps<{
  npcId: string | number;
  type: number;
  text: string;
  speaker?: number;
  prev?: boolean;
  next?: boolean;
}>();
const emit = defineEmits<{ (e: 'action', mode: number, selection: number): void }>();

const selected = ref<number | null>(null);
const inputValue = ref('');
const showPrev = computed(() => !!props.prev);
const showNext = computed(() => !!props.next);
const avatarSide = computed(() => (props.speaker ?? 0) >= 2);

/** 复刻 #L 菜单解析（UINpcTalk.cpp:1138-1221 strip_simple_choices）。 */
const menuOptions = computed(() => {
  const out: Array<{ label: string; next: string; selection: number }> = [];
  const re = /#L(\d+)#([\s\S]*?)#l/g;
  let m: RegExpExecArray | null;
  while ((m = re.exec(props.text || '')) !== null) out.push({ selection: Number(m[1]), label: stripMarks(m[2]), next: '' });
  return out;
});

/** 正文（去掉 #L 菜单段后显示，避免重复）。 */
const bodyText = computed(() => (props.text || '').replace(/#L\d+#[\s\S]*?#l/g, ''));

function stripMarks(s: string): string {
  return s.replace(/#(b|r|k|e|n|d|g|c|i|v|s|f|z|t|p|m|o|q|h|x|y)>/gi, '')
    .replace(/#(b|r|k|e|n|d|g|c|i|v|s|f|h)/gi, '')
    .replace(/#[A-Z]/g, '');
}

/**
 * 颜色/粗体标记 → HTML。映射严格对齐 GraphicsGL.cpp:
 * #b 蓝(:1041) #r 红(:1211) #k 深灰(:1138) #d 紫(:1065) #g 绿(:1111) #c 橙(:1058)
 * #e 粗(:1074) #n 取消粗(:1165)。数据类 #t/#z 道具名等 Web 无本地 ItemData，显示为占位名。
 */
function renderMarks(src: string): string {
  const esc = src.replace(/&/g, '&amp;').replace(/</g, '&lt;').replace(/>/g, '&gt;');
  const colors: Record<string, string> = { b: '#2b6cff', r: '#e03a3a', k: '#333333', d: '#8a2be2', g: '#1f9d55', c: '#e08b1a' };
  let out = '';
  let color = '';
  let bold = false;
  let i = 0;
  const s = esc;
  while (i < s.length) {
    if (s[i] === '\\' && s[i + 1] === 'r') { out += '<br/>'; i += 2; continue; }
    if (s[i] === '\\' && s[i + 1] === 'n') { out += '<br/>'; i += 2; continue; }
    if (s[i] === '#') {
      const c = s[i + 1];
      if (c === 'e' || c === 'E') { bold = true; i += 2; continue; }
      if (c === 'n' || c === 'N') { bold = false; i += 2; continue; }
      if (colors[c.toLowerCase()]) { color = colors[c.toLowerCase()]; i += 2; continue; }
      // 数据类占位：#t123#/#z123#→[道具123] #p123#→[NPC123] #m123#→[地图123]
      if (['t', 'z', 'p', 'm', 'o', 'q'].includes(c.toLowerCase())) {
        const end = s.indexOf('#', i + 2);
        if (end > i) {
          const id = s.slice(i + 2, end);
          const label = c.toLowerCase() === 'p' ? 'NPC' : c.toLowerCase() === 'm' ? '地图' : c.toLowerCase() === 'o' ? '怪物' : c.toLowerCase() === 'q' ? '技能' : '道具';
          out += `<span class="nt-token">[${label}${id}]</span>`;
          i = end + 1; continue;
        }
      }
      // #i/图标 等其余标记跳过
      if (/[a-zA-Z]/.test(c || '')) { i += 2; continue; }
    }
    const ch = s[i];
    const style = `${color ? `color:${color};` : ''}${bold ? 'font-weight:bold;' : ''}`;
    out += style ? `<span style="${style}">${ch}</span>` : ch;
    i++;
  }
  return out;
}
const renderedText = computed(() => renderMarks(bodyText.value));

function emitAction(mode: number) {
  emit('action', mode, selected.value ?? 0);
}
function chooseMenu() {
  if (selected.value !== null) emit('action', 1, selected.value);
}
watch(() => [props.type, props.text], () => { selected.value = null; inputValue.value = ''; });
</script>

<style scoped>
.npc-talk-stage { display: flex; flex-direction: column; align-items: center; padding: 12px; }
.npc-talk-window {
  width: 460px; min-height: 160px; position: relative;
  background: #f4efe2; border: 3px solid #7a5a30; border-radius: 4px;
  box-shadow: 0 0 0 2px #3a2a16, 4px 6px 14px rgba(0,0,0,.4);
  color: #222; font-family: 'Microsoft YaHei',SimSun,serif; font-size: 13px;
}
.nt-namebar { height: 22px; background: linear-gradient(#8a6a3a,#5a4322); border-bottom: 1px solid #3a2a16; display: flex; align-items: center; padding: 0 10px; }
.nt-name { color: #ffe9b0; font-weight: bold; }
.nt-body { display: flex; min-height: 90px; padding: 10px 12px 4px; }
.nt-avatar { width: 92px; flex: 0 0 92px; display: flex; align-items: flex-end; justify-content: center; }
.nt-avatar-right { order: 2; }
.nt-avatar-photo { width: 80px; height: 96px; background: linear-gradient(#c9b28a,#9c8259); border: 1px solid #7a5a30; display: flex; align-items: center; justify-content: center; font-size: 11px; color: #5a4322; }
.nt-text-area { flex: 1; padding: 2px 6px; }
.nt-text-shift { order: 1; }
.nt-text { line-height: 1.7; white-space: normal; word-break: break-all; min-height: 40px; }
.nt-token { color: #2b6cff; background: #e6eefc; padding: 0 2px; border-radius: 2px; }
.nt-menu { margin-top: 6px; }
.nt-menu-item { padding: 2px 6px; cursor: pointer; border: 1px dashed transparent; }
.nt-menu-item:hover { background: #fff3cf; }
.nt-menu-item.active { outline: 1px dotted #919191; background: #fff8e0; }
.nt-input-wrap { margin-top: 8px; }
.nt-input { width: 90%; height: 22px; border: 1px solid #7a5a30; background: #fff; padding: 0 6px; }
.nt-buttons { display: flex; gap: 8px; justify-content: center; padding: 8px 0 12px; flex-wrap: wrap; }
.nt-disclaimer { margin-top: 8px; font-size: 11px; color: #86909c; text-align: center; max-width: 460px; }
</style>
