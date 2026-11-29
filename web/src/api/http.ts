/**
 * HTTP 请求封装（基于原生 fetch）：
 * - 统一拼接 /api/v1 前缀、查询参数与 Authorization 头；
 * - 统一处理 401 登出跳转、非 JSON 响应与业务错误（success === false）；
 * - 提供 get/post/put/del 语法糖、文件下载以及 SSE 流式对话读取能力。
 */
import { ElMessage } from 'element-plus'

// Token 在 localStorage 中的键名
const TOKEN_KEY = 'eduagent-token'

/**
 * 读取本地保存的访问令牌。
 * @returns 令牌字符串；未登录时返回空串
 */
export function getToken(): string {
  return localStorage.getItem(TOKEN_KEY) || ''
}

/**
 * 写入 / 清除本地访问令牌。
 * @param token 令牌；传空值表示清除（登出）
 */
export function setToken(token: string) {
  if (token) localStorage.setItem(TOKEN_KEY, token)
  else localStorage.removeItem(TOKEN_KEY)
}

/** 单次请求的可选配置 */
type Options = {
  /** 请求方法，默认 GET */
  method?: string
  /** 请求体，存在时按 JSON 序列化并设置 Content-Type */
  body?: any
  /** 查询参数，空值（undefined/null/''）会被过滤 */
  params?: Record<string, any>
  /** 是否返回原始响应（当前实现未使用，保留扩展位） */
  raw?: boolean
}

/**
 * 将查询参数拼接到路径后，自动过滤空值并做 URL 编码。
 * @param path 请求路径
 * @param params 查询参数对象
 * @returns 带 query string 的完整路径
 */
function buildUrl(path: string, params?: Record<string, any>) {
  if (!params) return path
  const query = Object.entries(params)
    .filter(([, v]) => v !== undefined && v !== null && v !== '')
    .map(([k, v]) => `${encodeURIComponent(k)}=${encodeURIComponent(String(v))}`)
    .join('&')
  return query ? `${path}?${query}` : path
}

/**
 * 通用请求方法：注入鉴权头、解析响应并按统一约定返回业务数据。
 * @param path 业务路径（不含 /api/v1 前缀）
 * @param options 请求配置
 * @returns 后端 result.data（或纯文本响应）
 * @throws 401 时跳转登录并抛出；业务失败时提示并抛出 Error
 */
export async function request<T = any>(path: string, options: Options = {}): Promise<T> {
  const headers: Record<string, string> = {
    Accept: 'application/json'
  }
  // 有令牌则附带 Bearer 鉴权头
  const token = getToken()
  if (token) headers.Authorization = `Bearer ${token}`
  // 仅在有请求体时声明 JSON 类型，避免 GET 请求带上无意义的 Content-Type
  if (options.body !== undefined) headers['Content-Type'] = 'application/json'
  const response = await fetch(buildUrl(`/api/v1${path}`, options.params), {
    method: options.method || 'GET',
    headers,
    body: options.body !== undefined ? JSON.stringify(options.body) : undefined
  })
  // 401：清除令牌并跳转登录页（已在登录页则不重复跳转）
  if (response.status === 401) {
    setToken('')
    if (!location.pathname.startsWith('/login')) {
      location.href = '/login'
    }
    throw new Error('未登录或登录已过期')
  }
  const contentType = response.headers.get('content-type') || ''
  // 非 JSON 响应（如纯文本 / 文件流）：按文本返回，失败时以文本作为错误信息
  if (!contentType.includes('application/json')) {
    const text = await response.text()
    if (!response.ok) throw new Error(text || '请求失败')
    return text as unknown as T
  }
  const result = await response.json()
  // HTTP 非 2xx 或业务标记 success === false 均视为失败，统一弹出错误提示
  if (!response.ok || result.success === false) {
    const message = result.message || '请求失败'
    ElMessage.error(message)
    throw new Error(message)
  }
  // 约定响应结构为 { success, data, message }，业务数据从 data 字段取
  return result.data as T
}

/** GET 请求语法糖，参数通过 query string 传递 */
export const get = <T = any>(path: string, params?: Record<string, any>) =>
  request<T>(path, { params })

/** POST 请求语法糖，body 以 JSON 提交 */
export const post = <T = any>(path: string, body?: any) =>
  request<T>(path, { method: 'POST', body })

/** PUT 请求语法糖，body 以 JSON 提交 */
export const put = <T = any>(path: string, body?: any) =>
  request<T>(path, { method: 'PUT', body })

/** DELETE 请求语法糖 */
export const del = <T = any>(path: string) => request<T>(path, { method: 'DELETE' })

/**
 * 下载接口返回的文件流并触发浏览器保存。
 * @param path 业务路径（不含 /api/v1 前缀）
 * @param filename 保存的默认文件名
 * @param params 查询参数
 */
export async function download(path: string, filename: string, params?: Record<string, any>) {
  const token = getToken()
  const response = await fetch(buildUrl(`/api/v1${path}`, params), {
    headers: token ? { Authorization: `Bearer ${token}` } : {}
  })
  if (!response.ok) {
    ElMessage.error('导出失败')
    return
  }
  // 将响应转为 Blob，借助临时 <a> 标签触发下载后立即回收对象 URL
  const blob = await response.blob()
  const url = URL.createObjectURL(blob)
  const a = document.createElement('a')
  a.href = url
  a.download = filename
  document.body.appendChild(a)
  a.click()
  a.remove()
  URL.revokeObjectURL(url)
}

/** SSE 事件处理器映射：event 名 -> 处理函数（默认事件名为 message） */
export type StreamHandlers = Record<string, (payload: any) => void>

/**
 * 使用 fetch 读取 SSE，支持携带 Authorization 头。
 * 按 \n\n 切分事件块，解析 event / data 行后回调对应处理器；data 优先按 JSON 解析，失败则原样传出。
 * @param payload 发送给 /chat/stream 的请求体
 * @param handlers 事件名到处理函数的映射
 * @param signal 可选的中断信号，用于取消流式请求
 */
export async function streamChat(payload: any, handlers: StreamHandlers, signal?: AbortSignal): Promise<void> {
  const token = getToken()
  const response = await fetch('/api/v1/chat/stream', {
    method: 'POST',
    headers: {
      'Content-Type': 'application/json',
      Accept: 'text/event-stream',
      ...(token ? { Authorization: `Bearer ${token}` } : {})
    },
    body: JSON.stringify(payload),
    signal
  })
  if (!response.ok || !response.body) {
    throw new Error('无法建立流式连接')
  }
  const reader = response.body.getReader()
  const decoder = new TextDecoder('utf-8')
  // buffer 保存跨 chunk 未消费完的半截数据
  let buffer = ''
  while (true) {
    const { done, value } = await reader.read()
    if (done) break
    buffer += decoder.decode(value, { stream: true })
    // SSE 以空行分隔事件，循环消费缓冲区中所有完整事件块
    let index = buffer.indexOf('\n\n')
    while (index >= 0) {
      const block = buffer.slice(0, index)
      buffer = buffer.slice(index + 2)
      let eventName = 'message'
      const dataLines: string[] = []
      // 逐行解析 event: 与 data: 字段
      block.split('\n').forEach((line) => {
        if (line.startsWith('event:')) eventName = line.slice(6).trim()
        else if (line.startsWith('data:')) dataLines.push(line.slice(5).trim())
      })
      if (dataLines.length) {
        const raw = dataLines.join('\n')
        let data: any = raw
        try {
          data = JSON.parse(raw)
        } catch {
          // 保留原始文本
        }
        // 未注册的 event 名会被可选链安全忽略
        handlers[eventName]?.(data)
      }
      index = buffer.indexOf('\n\n')
    }
  }
}
