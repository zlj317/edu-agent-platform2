/**
 * 前端应用入口：
 * 创建 Vue 应用实例，注册 Element Plus（中文语言包）、全量图标、Pinia 状态管理与路由，
 * 并加载全局样式后挂载到 index.html 的 #app 节点。
 */
import { createApp } from 'vue'
import { createPinia } from 'pinia'
import ElementPlus from 'element-plus'
import zhCn from 'element-plus/es/locale/lang/zh-cn'
import 'element-plus/dist/index.css'
import 'element-plus/theme-chalk/dark/css-vars.css'
import * as ElementPlusIconsVue from '@element-plus/icons-vue'
import App from './App.vue'
import router from './router'
import './styles/index.scss'

const app = createApp(App)

// 全局注册 @element-plus/icons-vue 的全部图标，模板中可直接按名称使用（如 <Setting />）
for (const [key, component] of Object.entries(ElementPlusIconsVue)) {
  app.component(key, component)
}

app.use(createPinia()) // 状态管理，session store 依赖它
app.use(router) // 路由（含登录守卫）
app.use(ElementPlus, { locale: zhCn }) // UI 组件库，统一使用简体中文文案
app.mount('#app')
