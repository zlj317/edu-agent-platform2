/**
 * Vite 构建 / 开发服务器配置：
 * - 注册 Vue 插件；
 * - 提供 @ -> src 路径别名；
 * - 开发环境将 /api 反向代理到后端（单体版 8088，微服务版经 VITE_API_TARGET 指向网关）；
 * - 通过自定义插件把仓库 docs 下的设计说明书以 /docs/design-spec.md 暴露给前端。
 */
import { defineConfig, loadEnv } from 'vite'
import vue from '@vitejs/plugin-vue'
import { fileURLToPath, URL } from 'node:url'
import fs from 'node:fs'

// 设计说明书在仓库中的绝对路径（web 目录的上一级 docs 目录）
const designDocPath = fileURLToPath(new URL('../docs/企业级AI-Agent平台项目设计说明书.md', import.meta.url))

/** 将仓库 docs 下的设计说明书以 /docs/design-spec.md 提供给前端（开发中间件 + 构建产物） */
function designDocPlugin() {
  return {
    name: 'eduagent-design-doc',
    // 开发态：注册中间件直接流式返回 Markdown 文件
    configureServer(server: any) {
      server.middlewares.use('/docs/design-spec.md', (_req: any, res: any) => {
        res.setHeader('Content-Type', 'text/markdown; charset=utf-8')
        fs.createReadStream(designDocPath).pipe(res)
      })
    },
    // 构建态：把设计说明书作为静态资源一并输出到 dist/docs 下
    generateBundle(this: any) {
      this.emitFile({
        type: 'asset',
        fileName: 'docs/design-spec.md',
        source: fs.readFileSync(designDocPath, 'utf-8')
      })
    }
  }
}

export default defineConfig(({ mode }) => {
  // 读取 .env 系列文件（前缀为空，即读取全部变量）
  const env = loadEnv(mode, process.cwd(), '')
  // 单体版默认 8088；微服务版通过 VITE_API_TARGET=http://127.0.0.1:9080 指向网关
  const apiTarget = env.VITE_API_TARGET || 'http://127.0.0.1:8088'

  return {
    plugins: [vue(), designDocPlugin()],
    resolve: {
      alias: {
        // 代码中 @/xxx 指向 src/xxx
        '@': fileURLToPath(new URL('./src', import.meta.url))
      }
    },
    server: {
      host: '127.0.0.1',
      port: 5173,
      proxy: {
        // 开发态 /api 前缀请求转发到后端，避免跨域
        '/api': {
          target: apiTarget,
          changeOrigin: true
        }
      }
    },
    build: {
      // 放宽单 chunk 体积告警阈值，避免 Element Plus / ECharts 触发噪音告警
      chunkSizeWarningLimit: 1600
    }
  }
})

