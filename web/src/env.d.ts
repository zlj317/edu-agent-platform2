/**
 * TypeScript / Vite 环境声明：
 * - 引入 vite/client 类型（import.meta.env、静态资源模块等）；
 * - 声明 *.vue 模块的类型，使 TS 能识别单文件组件导入。
 */
/// <reference types="vite/client" />

declare module '*.vue' {
  import type { DefineComponent } from 'vue'
  const component: DefineComponent<{}, {}, any>
  export default component
}
