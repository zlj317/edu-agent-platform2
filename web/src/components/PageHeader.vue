<!--
  页面标题头组件：
  统一各业务页的标题区样式，支持顶部小标签（eyebrow）、主标题、副标题，
  并通过 actions 具名插槽放置右侧操作按钮。
-->
<template>
  <div class="page-header">
    <!-- 左侧标题区：小标签 + 主标题 + 副标题（后两者可选） -->
    <div>
      <div v-if="eyebrow" class="page-eyebrow">{{ eyebrow }}</div>
      <h1 class="page-title">{{ title }}</h1>
      <p v-if="subtitle" class="page-subtitle">{{ subtitle }}</p>
    </div>
    <!-- 右侧操作区：由父组件通过 #actions 插槽注入 -->
    <div class="page-actions">
      <slot name="actions" />
    </div>
  </div>
</template>

<script setup lang="ts">
/**
 * 组件属性：
 * - title：主标题（必填）
 * - subtitle：副标题说明
 * - eyebrow：标题上方的小号分类标签
 */
defineProps<{ title: string; subtitle?: string; eyebrow?: string }>()
</script>

<style scoped>
/* 小标签：大写字母 + 前置短横线装饰 */
.page-eyebrow {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  font-size: 11px;
  font-weight: 650;
  letter-spacing: 0.14em;
  text-transform: uppercase;
  color: var(--brand-600);
  margin-bottom: 8px;
}
/* 标签前的品牌色短线 */
.page-eyebrow::before {
  content: '';
  width: 18px;
  height: 2px;
  border-radius: 2px;
  background: var(--brand-500);
}
</style>
