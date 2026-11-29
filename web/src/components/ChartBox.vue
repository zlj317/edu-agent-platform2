<!--
  ECharts 图表容器组件：
  负责初始化图表实例、响应 option 变化重绘，并通过 ResizeObserver 跟随容器尺寸自适应；
  卸载时释放实例，避免内存泄漏。
-->
<template>
  <!-- 图表挂载节点：height 支持数字（按 px）或字符串（如 '100%'） -->
  <div ref="el" class="chart-box" :style="{ height: typeof height === 'number' ? `${height}px` : height }" />
</template>

<script setup lang="ts">
import { onBeforeUnmount, onMounted, ref, watch } from 'vue'
import * as echarts from 'echarts'

/**
 * 组件属性：
 * - option：ECharts 配置对象（深度监听，变化即重绘）
 * - height：图表高度，默认 300
 */
const props = withDefaults(defineProps<{ option: any; height?: number | string }>(), { height: 300 })
// 图表 DOM 引用
const el = ref<HTMLElement>()
// ECharts 实例（非响应式，避免被 Vue 代理影响性能）
let chart: echarts.ECharts | null = null
// 容器尺寸监听器
let observer: ResizeObserver | null = null

/** 以 notMerge 方式应用最新配置，保证切换数据时不残留旧系列 */
function render() {
  if (!chart || !props.option) return
  chart.setOption(props.option, true)
}

// 挂载后初始化实例、首绘并开启尺寸自适应
onMounted(() => {
  if (el.value) {
    chart = echarts.init(el.value)
    render()
    observer = new ResizeObserver(() => chart?.resize())
    observer.observe(el.value)
  }
})

// option 深度变化时重新渲染
watch(
  () => props.option,
  () => render(),
  { deep: true }
)

// 卸载前断开监听并销毁实例
onBeforeUnmount(() => {
  observer?.disconnect()
  chart?.dispose()
  chart = null
})
</script>

<style scoped>
/* 容器默认占满父级宽度，高度由内联样式决定 */
.chart-box {
  width: 100%;
}
</style>
