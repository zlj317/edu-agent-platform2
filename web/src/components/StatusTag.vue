<!--
  状态标签组件：
  根据状态文案自动匹配语义色（成功 / 警示 / 危险 / 中性 / 信息），以「圆点 + 文本」形式展示。
  适用于 Agent、工具、评测、告警等各类状态字段。
-->
<template>
  <span class="status-tag" :class="cls">
    <span class="dot" :class="dotClass" />
    {{ text }}
  </span>
</template>

<script setup lang="ts">
import { computed } from 'vue'

/**
 * 组件属性：
 * - status：原始状态文案（用于匹配语义色）
 * - text：展示文案，缺省时回退为 status
 */
const props = defineProps<{ status: string; text?: string }>()

// 依据关键字正则匹配语义色：ok 成功、warn 进行中、danger 失败、muted 未开始，其余为 info
const tone = computed(() => {
  const s = props.status || ''
  if (/(已发布|正常|健康|成功|启用|通过|已完成|已就绪|在线|PASS|OK|生效)/i.test(s)) return 'ok'
  if (/(灰度|运行中|索引中|处理中|测试|降级|进行中|待确认|部分)/.test(s)) return 'warn'
  if (/(失败|未通过|被拦截|异常|错误|FAIL|停用|已停用|离线|告警|危险)/i.test(s)) return 'danger'
  if (/(草稿|待处理|待发布|未开始|归档)/.test(s)) return 'muted'
  return 'info'
})
// 标签容器的语义类名
const cls = computed(() => `tone-${tone.value}`)
// 圆点类名：复用全局 .dot 的 warn/danger/info 修饰色
const dotClass = computed(() => ({ ok: '', warn: 'warn', danger: 'danger', muted: '', info: 'info' }[tone.value]))
// 展示文案：优先使用 text，否则回退到 status
const text = computed(() => props.text || props.status)
</script>

<style scoped>
/* 标签基础样式：胶囊圆角 + 细边框，单行不换行 */
.status-tag {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  height: 24px;
  padding: 0 9px;
  border-radius: 7px;
  font-size: 12px;
  font-weight: 550;
  white-space: nowrap;
  border: 1px solid transparent;
}
/* 标签内圆点更小，且去掉全局光晕 */
.status-tag .dot {
  width: 6px;
  height: 6px;
  box-shadow: none;
}
/* 成功态 */
.tone-ok {
  color: #0f766e;
  background: rgba(18, 160, 133, 0.09);
  border-color: rgba(18, 160, 133, 0.16);
}
.tone-ok .dot {
  background: #12a085;
}
/* 警示态 */
.tone-warn {
  color: #a16207;
  background: rgba(245, 158, 11, 0.11);
  border-color: rgba(245, 158, 11, 0.2);
}
.tone-warn .dot {
  background: #f59e0b;
}
/* 危险态 */
.tone-danger {
  color: #be123c;
  background: rgba(244, 63, 94, 0.09);
  border-color: rgba(244, 63, 94, 0.16);
}
.tone-danger .dot {
  background: #f43f5e;
}
/* 信息态（紫色） */
.tone-info {
  color: #4c3fd8;
  background: rgba(109, 94, 248, 0.1);
  border-color: rgba(109, 94, 248, 0.18);
}
.tone-info .dot {
  background: #6d5ef8;
}
/* 中性态（弱化灰） */
.tone-muted {
  color: var(--text-2);
  background: var(--bg-soft);
  border-color: var(--border);
}
.tone-muted .dot {
  background: var(--text-3);
}
/* 深色模式下提高文字对比度 */
html.dark .tone-ok {
  color: #5eead4;
}
html.dark .tone-warn {
  color: #fcd34d;
}
html.dark .tone-danger {
  color: #fda4af;
}
html.dark .tone-info {
  color: #c4bcff;
}
</style>
