<!--
  轻量 Markdown 渲染组件：
  自行实现标题、代码块、图片、分割线、表格、引用、有序/无序列表与段落的最小解析，
  输出 HTML 并以 v-html 渲染；同时把 [n] 形式的引用标记转为可点击角标，
  点击时向父组件 emit('cite', 序号)。仅支持项目内需要的语法子集，避免引入额外依赖。
-->
<template>
  <div class="markdown-body" v-html="html" @click="onClick" />
</template>

<script setup lang="ts">
import { computed } from 'vue'

/**
 * 组件属性：
 * - content：原始 Markdown 文本
 * 事件：
 * - cite：点击引用角标时触发，参数为引用序号
 */
const props = defineProps<{ content: string }>()
const emit = defineEmits<{ (e: 'cite', idx: number): void }>()

/** HTML 转义，避免 Markdown 内容中的特殊字符破坏结构或造成注入 */
function escapeHtml(text: string) {
  return text
    .replace(/&/g, '&amp;')
    .replace(/</g, '&lt;')
    .replace(/>/g, '&gt;')
    .replace(/"/g, '&quot;')
}

/** 行内语法处理：先转义，再依次替换行内代码、加粗与 [n] 引用角标 */
function inline(text: string) {
  let out = escapeHtml(text)
  out = out.replace(/`([^`]+)`/g, '<code>$1</code>')
  out = out.replace(/\*\*([^*]+)\*\*/g, '<strong>$1</strong>')
  out = out.replace(/\[(\d+)\]/g, '<span class="cite-ref" data-idx="$1">$1</span>')
  return out
}

/**
 * 逐行扫描 Markdown 并生成 HTML 片段数组。
 * 按块级语法分派：代码块、标题、图片、分割线、表格、引用、有序列表、无序列表，其余按段落处理。
 * @param markdown 原始 Markdown 文本
 * @returns 拼接后的 HTML 字符串
 */
function parse(markdown: string) {
  if (!markdown) return ''
  const lines = markdown.replace(/\r/g, '').split('\n')
  const html: string[] = []
  let i = 0
  while (i < lines.length) {
    const line = lines[i]
    // 跳过空行
    if (!line.trim()) {
      i++
      continue
    }
    // 代码块：``` 包裹，内容仅做转义不做行内解析
    if (line.trim().startsWith('```')) {
      const code: string[] = []
      i++
      while (i < lines.length && !lines[i].trim().startsWith('```')) {
        code.push(escapeHtml(lines[i]))
        i++
      }
      i++
      html.push(`<pre><code>${code.join('\n')}</code></pre>`)
      continue
    }
    // 标题：# ~ ####（最多支持 4 级），去掉行尾可能的 {#anchor} 标记
    if (/^#{1,4}\s/.test(line)) {
      const level = Math.min(4, line.match(/^#+/)![0].length)
      html.push(`<h${level}>${inline(line.replace(/^#+\s*/, '').replace(/\s*\{[^}]*\}\s*$/, ''))}</h${level}>`)
      i++
      continue
    }
    // 图片：单独成行的 ![alt](src)
    const imageMatch = line.trim().match(/^!\[([^\]]*)\]\(([^)]+)\)$/)
    if (imageMatch) {
      const [, alt, src] = imageMatch
      // 原文档中的插图资源未随仓库提供，直接展示带说明的占位块，避免产生无效请求
      if (/^assets\//.test(src)) {
        html.push(
          `<figure class="md-figure is-missing"><figcaption>${escapeHtml(alt)}` +
            `（可在 docs/06-UML设计.md 查看对应 UML 图）</figcaption></figure>`
        )
      } else {
        // 其他图片正常输出，加载失败时由 onerror 给 figure 打上缺失标记
        html.push(
          `<figure class="md-figure"><img src="${escapeHtml(src)}" alt="${escapeHtml(alt)}" ` +
            `onerror="this.parentElement.classList.add('is-missing')"/>` +
            `<figcaption>${escapeHtml(alt)}</figcaption></figure>`
        )
      }
      i++
      continue
    }
    // 分割线：独占一行的 ---
    if (/^\s*---\s*$/.test(line)) {
      html.push('<hr/>')
      i++
      continue
    }
    // 表格：连续以 | 开头的行；分隔行（|---|）会被过滤掉
    if (line.trim().startsWith('|')) {
      const rows: string[][] = []
      while (i < lines.length && lines[i].trim().startsWith('|')) {
        const cells = lines[i].trim().replace(/^\||\|$/g, '').split('|').map((c) => c.trim())
        if (!cells.every((c) => /^:?-{2,}:?$/.test(c))) rows.push(cells)
        i++
      }
      if (rows.length) {
        // 首行作为表头，其余作为表体
        const [head, ...body] = rows
        html.push('<table><thead><tr>' + head.map((c) => `<th>${inline(c)}</th>`).join('') + '</tr></thead><tbody>')
        body.forEach((row) => {
          html.push('<tr>' + row.map((c) => `<td>${inline(c)}</td>`).join('') + '</tr>')
        })
        html.push('</tbody></table>')
      }
      continue
    }
    // 引用块：连续的 > 开头行，行间以 <br/> 连接
    if (/^\s*>\s?/.test(line)) {
      const quotes: string[] = []
      while (i < lines.length && /^\s*>\s?/.test(lines[i])) {
        quotes.push(lines[i].replace(/^\s*>\s?/, ''))
        i++
      }
      html.push(`<blockquote>${quotes.map(inline).join('<br/>')}</blockquote>`)
      continue
    }
    // 有序列表
    if (/^\s*\d+\.\s/.test(line)) {
      const items: string[] = []
      while (i < lines.length && /^\s*\d+\.\s/.test(lines[i])) {
        items.push(lines[i].replace(/^\s*\d+\.\s/, ''))
        i++
      }
      html.push('<ol>' + items.map((it) => `<li>${inline(it)}</li>`).join('') + '</ol>')
      continue
    }
    // 无序列表（- 或 *）
    if (/^\s*[-*]\s/.test(line)) {
      const items: string[] = []
      while (i < lines.length && /^\s*[-*]\s/.test(lines[i])) {
        items.push(lines[i].replace(/^\s*[-*]\s/, ''))
        i++
      }
      html.push('<ul>' + items.map((it) => `<li>${inline(it)}</li>`).join('') + '</ul>')
      continue
    }
    // 其余情况按普通段落输出
    html.push(`<p>${inline(line)}</p>`)
    i++
  }
  return html.join('')
}

// 渲染结果：content 变化时重新解析
const html = computed(() => parse(props.content || ''))

/** 事件委托：点击引用角标时读取 data-idx 并向上抛出 cite 事件 */
function onClick(event: MouseEvent) {
  const target = event.target as HTMLElement
  if (target?.classList?.contains('cite-ref')) {
    emit('cite', Number(target.dataset.idx))
  }
}
</script>
