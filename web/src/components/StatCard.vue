<!--
  指标卡片组件：
  展示单个 KPI 的图标、名称、数值、单位、环比变化与底部说明，并可内嵌迷你趋势图（Sparkline）。
  常用于运营总览等页面的顶部数据卡片。
-->
<template>
  <div class="stat-card card" :class="`tone-${tone}`">
    <!-- 顶部：图标 + 指标名，右侧为环比变化 -->
    <div class="stat-top">
      <div class="stat-label">
        <span class="icon-tile" :class="tone">
          <el-icon><component :is="icon" /></el-icon>
        </span>
        <span>{{ label }}</span>
      </div>
      <span v-if="delta !== undefined" class="delta" :class="deltaClass">
        <el-icon><component :is="trend === 'down' ? 'CaretBottom' : 'CaretTop'" /></el-icon>
        {{ Math.abs(delta) }}{{ deltaUnit }}
      </span>
    </div>
    <!-- 数值行：主数值 + 单位，右侧可选迷你趋势图 -->
    <div class="stat-value-row">
      <div class="stat-value">
        {{ displayValue }}<span v-if="unit" class="stat-unit">{{ unit }}</span>
      </div>
      <Sparkline v-if="spark?.length" :data="spark" :color="sparkColor" :width="108" :height="36" />
    </div>
    <!-- 底部说明文案 -->
    <div class="stat-foot">
      <span class="dim tiny">{{ hint }}</span>
    </div>
  </div>
</template>

<script setup lang="ts">
import { computed } from 'vue'
import Sparkline from './Sparkline.vue'

/**
 * 组件属性：
 * - label：指标名称
 * - value：指标数值
 * - unit：数值单位（如 %、ms）
 * - delta：环比变化值（有值时显示右上角变化标签）
 * - deltaUnit：变化值单位，默认 %
 * - trend：变化方向，'down' 表示下降
 * - tone：主题色，影响图标底色与光晕，默认 brand
 * - icon：Element Plus 图标名，默认 DataLine
 * - hint：底部说明文字
 * - spark：迷你趋势图数据点
 */
const props = withDefaults(
  defineProps<{
    label: string
    value: number
    unit?: string
    delta?: number
    deltaUnit?: string
    trend?: string
    tone?: string
    icon?: string
    hint?: string
    spark?: number[]
  }>(),
  {
    tone: 'brand',
    icon: 'DataLine',
    trend: 'up',
    deltaUnit: '%',
    hint: ''
  }
)

// 数值展示格式化：空值显示 '-'；万级以上加千分位整数，其余保留最多 2 位小数
const displayValue = computed(() => {
  if (props.value === null || props.value === undefined) return '-'
  if (props.value >= 10000) return props.value.toLocaleString('zh-CN')
  return props.value.toLocaleString('zh-CN', { maximumFractionDigits: 2 })
})

// 变化标签样式：下降为 is-down，其余为 is-up
const deltaClass = computed(() => (props.trend === 'down' ? 'is-down' : 'is-up'))
// 迷你趋势图颜色：根据主题色映射到具体色值，未知主题回退为品牌绿
const sparkColor = computed(() => {
  const map: Record<string, string> = {
    primary: '#12a085',
    brand: '#12a085',
    cyan: '#0891b2',
    violet: '#6d5ef8',
    amber: '#f59e0b',
    emerald: '#10b981',
    blue: '#3b82f6'
  }
  return map[props.tone] || '#12a085'
})
</script>

<style scoped>
/* 卡片本体：相对定位以便放置右下角装饰光斑 */
.stat-card {
  padding: 18px 20px 16px;
  position: relative;
  overflow: hidden;
}
/* 右下角径向渐变光斑（品牌色） */
.stat-card::after {
  content: '';
  position: absolute;
  inset: auto -30px -60px auto;
  width: 150px;
  height: 150px;
  border-radius: 50%;
  background: radial-gradient(circle, rgba(18, 160, 133, 0.08), transparent 65%);
  pointer-events: none;
}
/* 不同主题色对应的光斑颜色 */
.tone-violet::after {
  background: radial-gradient(circle, rgba(109, 94, 248, 0.1), transparent 65%);
}
.tone-amber::after {
  background: radial-gradient(circle, rgba(245, 158, 11, 0.1), transparent 65%);
}
/* 顶部行：左侧标签区与右侧变化标签两端对齐 */
.stat-top {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 10px;
}
.stat-label {
  display: flex;
  align-items: center;
  gap: 10px;
  font-size: 13px;
  color: var(--text-2);
  font-weight: 550;
}
/* 标签内图标缩小以适配卡片密度 */
.stat-label .icon-tile {
  width: 32px;
  height: 32px;
  font-size: 15px;
  border-radius: 9px;
}
/* 变化标签：上升 / 下降两套配色，深色模式另有覆盖 */
.delta {
  display: inline-flex;
  align-items: center;
  gap: 2px;
  font-size: 12px;
  font-weight: 650;
  padding: 3px 7px;
  border-radius: 7px;
}
.delta.is-up {
  color: #0f766e;
  background: rgba(18, 160, 133, 0.1);
}
.delta.is-down {
  color: #b45309;
  background: rgba(245, 158, 11, 0.12);
}
html.dark .delta.is-up {
  color: #5eead4;
  background: rgba(18, 160, 133, 0.16);
}
html.dark .delta.is-down {
  color: #fcd34d;
  background: rgba(245, 158, 11, 0.14);
}
/* 数值行：主数值与迷你趋势图底部对齐 */
.stat-value-row {
  display: flex;
  align-items: flex-end;
  justify-content: space-between;
  gap: 8px;
  margin-top: 14px;
}
/* 主数值：大号等宽数字，避免跳动 */
.stat-value {
  font-size: 28px;
  font-weight: 720;
  letter-spacing: -0.03em;
  line-height: 1.1;
  font-variant-numeric: tabular-nums;
}
.stat-unit {
  font-size: 12px;
  font-weight: 500;
  color: var(--text-3);
  margin-left: 4px;
  letter-spacing: 0;
}
.stat-foot {
  margin-top: 12px;
  display: flex;
  align-items: center;
  gap: 6px;
  min-height: 18px;
}
</style>
