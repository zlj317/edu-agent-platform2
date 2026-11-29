<!--
  迷你趋势图组件（纯 SVG，无第三方依赖）：
  将一组数值归一化后绘制折线、渐变面积与末端圆点，适合嵌在指标卡片中。
-->
<template>
  <svg :width="width" :height="height" class="sparkline" :viewBox="`0 0 ${width} ${height}`">
    <!-- 面积渐变定义：顶部半透明到完全透明 -->
    <defs>
      <linearGradient :id="gradientId" x1="0" y1="0" x2="0" y2="1">
        <stop offset="0%" :stop-color="color" stop-opacity="0.28" />
        <stop offset="100%" :stop-color="color" stop-opacity="0" />
      </linearGradient>
    </defs>
    <!-- 折线下方的渐变面积 -->
    <path v-if="areaPath" :d="areaPath" :fill="`url(#${gradientId})`" />
    <!-- 趋势折线 -->
    <polyline :points="points" fill="none" :stroke="color" stroke-width="2" stroke-linecap="round" stroke-linejoin="round" />
    <!-- 最后一个数据点的圆点标记 -->
    <circle v-if="lastPoint" :cx="lastPoint.x" :cy="lastPoint.y" r="2.8" :fill="color" />
  </svg>
</template>

<script setup lang="ts">
import { computed } from 'vue'

/**
 * 组件属性：
 * - data：数值序列
 * - color：线条与面积主色，默认品牌绿
 * - width / height：画布尺寸（px）
 */
const props = withDefaults(defineProps<{ data: number[]; color?: string; width?: number; height?: number }>(), {
  color: '#12a085',
  width: 118,
  height: 38
})

// 每个实例独立的渐变 id，避免同页多个图表互相覆盖
const gradientId = `spark-${Math.random().toString(36).slice(2, 8)}`
// 归一化到 0~1：无数据时使用默认占位序列；range 为 0 时兜底为 1 防止除零
const normalized = computed(() => {
  const values = props.data?.length ? props.data : [1, 2, 1.5, 2.5, 2]
  const min = Math.min(...values)
  const max = Math.max(...values)
  const range = max - min || 1
  return values.map((v) => (v - min) / range)
})
// 将归一化值映射为画布坐标（四周预留 2px 内边距）
const coords = computed(() =>
  normalized.value.map((v, i) => ({
    x: 2 + (i / Math.max(1, normalized.value.length - 1)) * (props.width - 4),
    y: props.height - 4 - v * (props.height - 8)
  }))
)
// polyline 的 points 属性字符串
const points = computed(() => coords.value.map((c) => `${c.x},${c.y}`).join(' '))
// 面积路径：从底部左侧起，沿折线走完后闭合到底部右侧
const areaPath = computed(() => {
  if (!coords.value.length) return ''
  const first = coords.value[0]
  const last = coords.value[coords.value.length - 1]
  return `M ${first.x},${props.height - 2} L ${coords.value.map((c) => `${c.x},${c.y}`).join(' L ')} L ${last.x},${props.height - 2} Z`
})
// 最后一组坐标，用于绘制末端圆点
const lastPoint = computed(() => coords.value[coords.value.length - 1])
</script>

<style scoped>
/* 允许线条/圆点超出 viewBox 边缘而不被裁切 */
.sparkline {
  display: block;
  overflow: visible;
}
</style>
