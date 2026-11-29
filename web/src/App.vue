<!--
  App 根组件：仅承载路由出口。
  挂载时读取本地持久化的主题偏好并同步到 <html> 的 dark 类，
  保证刷新页面后深色 / 浅色主题不会闪烁回默认值。
-->
<template>
  <!-- 路由视图：登录页与 ConsoleLayout 均由其渲染 -->
  <router-view />
</template>

<script setup lang="ts">
import { onMounted } from 'vue'

// 首屏恢复主题：localStorage 无记录时默认浅色
onMounted(() => {
  const theme = localStorage.getItem('eduagent-theme') || 'light'
  document.documentElement.classList.toggle('dark', theme === 'dark')
})
</script>
