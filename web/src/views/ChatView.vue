<!--
  ChatView.vue — 对话工作台
  页面用途：三栏布局的 Agent 对话主界面：左侧会话列表，中间多轮对话（SSE 流式输出、工具调用、
           引用溯源、反馈与轨迹），右侧运行洞察（轨迹 / 引用 / 上下文三个 Tab）。
  数据来源：agentApi.list、systemApi.models、chatApi.conversations/detail/feedback/remove、
           knowledgeApi.preview、toolApi.approve、observabilityApi.traceDetail；对话主流程走 streamChat（SSE）。
  主要交互：切换 Agent/模型、新建/选择/删除会话、流式提问与停止、工具写操作审批、
           点击引用打开受控预览抽屉、切换洞察 Tab、复制/点赞/重新生成。
-->
<template>
  <!-- 三栏工作台：会话列表 + 对话主区 + 运行洞察 -->
  <div class="chat-page">
    <!-- 左栏会话列表：mobileConvHidden 控制小屏抽屉式显隐 -->
    <aside class="conv-panel card" :class="{ hidden: mobileConvHidden }">
      <div class="conv-head">
        <div class="conv-title">
          <b>会话</b>
          <span class="pill">{{ conversations.length }}</span>
        </div>
        <el-tooltip content="新建对话" placement="bottom">
          <button class="new-chat" @click="newChat">
            <el-icon><Plus /></el-icon>
          </button>
        </el-tooltip>
      </div>
      <div class="conv-search">
        <el-input v-model="convKeyword" size="small" placeholder="搜索会话" :prefix-icon="Search" clearable />
      </div>
      <!-- 会话分组列表：groupedConversations 已按"今天/更早"分组并过滤关键词 -->
      <div class="conv-list">
        <template v-for="group in groupedConversations" :key="group.label">
          <div class="conv-group">{{ group.label }}</div>
          <div
            v-for="c in group.items"
            :key="c.id"
            class="conv-item"
            :class="{ active: c.id === currentConvId }"
            @click="selectConversation(c.id)"
          >
            <div class="conv-icon"><el-icon><ChatDotRound /></el-icon></div>
            <div class="conv-body">
              <div class="conv-name">{{ c.title }}</div>
              <div class="conv-meta">
                <span>{{ c.agentName }}</span>
                <span>·</span>
                <span>{{ c.messageCount }} 条</span>
              </div>
              <div class="conv-last">{{ c.lastMessage || '暂无消息' }}</div>
            </div>
            <el-dropdown trigger="click" @command="(cmd: string) => onConvCommand(cmd, c)">
              <button class="conv-more" @click.stop><el-icon><MoreFilled /></el-icon></button>
              <template #dropdown>
                <el-dropdown-menu>
                  <el-dropdown-item command="rename">重命名</el-dropdown-item>
                  <el-dropdown-item command="delete" divided>删除会话</el-dropdown-item>
                </el-dropdown-menu>
              </template>
            </el-dropdown>
          </div>
        </template>
        <div v-if="!groupedConversations.length" class="conv-empty">
          <el-icon><ChatLineSquare /></el-icon>
          <span>还没有会话</span>
          <small>点击右上角 + 开始第一次提问</small>
        </div>
      </div>
      <!-- 会话底部状态：记忆服务在线提示 -->
      <div class="conv-foot">
        <span class="dot" />
        <span>记忆已开启 · 三层记忆同步中</span>
      </div>
    </aside>

    <!-- 中间对话主区 -->
    <section class="chat-main card">
      <!-- 对话头部：Agent 选择、场景/版本信息，模型选择与新建/洞察开关 -->
      <header class="chat-head">
        <div class="head-left">
          <button class="mobile-conv-btn" @click="mobileConvHidden = !mobileConvHidden">
            <el-icon><Expand /></el-icon>
          </button>
          <el-select v-model="agentId" class="agent-select" popper-class="agent-popper" @change="onAgentChange">
            <template #prefix>
              <span class="agent-mini">{{ currentAgent?.name?.slice(0, 1) || 'A' }}</span>
            </template>
            <el-option v-for="a in agents" :key="a.id" :label="a.name" :value="a.id">
              <div class="agent-option">
                <span class="agent-mini">{{ a.name.slice(0, 1) }}</span>
                <div>
                  <b>{{ a.name }}</b>
                  <small>{{ a.scene }} · {{ a.modelName }} · {{ a.version }}</small>
                </div>
                <StatusTag :status="a.status" />
              </div>
            </el-option>
          </el-select>
          <div class="agent-meta">
            <span class="dot pulse" />
            <span>{{ currentAgent?.scene }}</span>
            <span class="divider-v" />
            <span class="mono">{{ currentAgent?.version }}</span>
          </div>
        </div>
        <div class="head-right">
          <el-select v-model="modelId" size="small" class="model-select" placeholder="模型">
            <el-option v-for="m in chatModels" :key="m.id" :label="m.name" :value="m.id">
              <div class="model-option">
                <span class="model-dot" :style="{ background: modelColor(m.id) }" />
                <span>{{ m.name }}</span>
                <small>{{ m.deployment }} · {{ m.latencyP95 }}ms</small>
              </div>
            </el-option>
          </el-select>
          <el-tooltip content="清空当前会话" placement="bottom">
            <button class="icon-btn" @click="newChat"><el-icon><EditPen /></el-icon></button>
          </el-tooltip>
          <el-tooltip :content="rightOpen ? '收起运行洞察' : '展开运行洞察'" placement="bottom">
            <button class="icon-btn" :class="{ active: rightOpen }" @click="rightOpen = !rightOpen">
              <el-icon><Aim /></el-icon>
            </button>
          </el-tooltip>
        </div>
      </header>

      <!-- 消息滚动区：ref 用于流式输出时自动滚到底部 -->
      <div ref="messageArea" class="message-area">
        <!-- 空会话欢迎态：光球动画 + 问候语 + 建议问题卡片 -->
        <div v-if="!messages.length" class="chat-empty">
          <div class="orb">
            <div class="orb-ring r1" />
            <div class="orb-ring r2" />
            <div class="orb-core">EA</div>
          </div>
          <h2>{{ greeting }}，{{ session.user?.name }}</h2>
          <p>我是 {{ currentAgent?.name || '教学助理' }}，基于教材与实验指导书作答，<b>每个结论都会标注出处</b>。</p>
          <div class="suggest-grid">
            <button v-for="s in suggestions" :key="s.title" class="suggest-card" @click="send(s.question)">
              <span class="suggest-icon" :class="s.tone"><el-icon><component :is="s.icon" /></el-icon></span>
              <span class="suggest-text">
                <b>{{ s.title }}</b>
                <small>{{ s.desc }}</small>
              </span>
              <el-icon class="suggest-arrow"><Right /></el-icon>
            </button>
          </div>
          <div class="capability-row">
            <span><el-icon><Link /></el-icon> 引用溯源</span>
            <span><el-icon><Connection /></el-icon> MCP 工具</span>
            <span><el-icon><Notebook /></el-icon> 长期记忆</span>
            <span><el-icon><Lock /></el-icon> 双向护栏</span>
          </div>
        </div>

        <!-- 消息列表：用户消息为气泡，助手消息含思考态、Markdown、工具卡、引用与操作条 -->
        <div v-else class="messages">
          <div v-for="m in messages" :key="m.id" class="msg" :class="m.role">
            <div v-if="m.role === 'assistant'" class="msg-avatar">EA</div>
            <div class="msg-main">
              <div class="msg-head">
                <b>{{ m.role === 'user' ? session.user?.name : currentAgent?.name || 'EduAgent' }}</b>
                <span class="msg-time">{{ shortTime(m.createdAt) }}</span>
                <span v-if="m.role === 'assistant' && m.latencyMs" class="pill tiny-pill">{{ m.latencyMs }}ms</span>
                <span v-if="m.role === 'assistant' && m.tokens" class="pill tiny-pill">{{ m.tokens }} tokens</span>
              </div>
              <div v-if="m.role === 'user'" class="user-bubble">{{ m.content }}</div>
              <template v-else>
                <div v-if="!m.content && m.streaming" class="thinking">
                  <span /><span /><span />
                  <em>正在理解问题、召回知识并规划步骤…</em>
                </div>
                <MarkdownView v-else :content="m.content" @cite="onCite" />
                <span v-if="m.streaming && m.content" class="cursor" />

                <!-- 工具调用卡：requiresApproval 为 true 时展示确认/驳回（HITL 写操作审批） -->
                <div v-if="m.tools?.length" class="tool-cards">
                  <div v-for="t in m.tools" :key="t.toolName + t.step" class="tool-card" :class="{ pending: t.requiresApproval }">
                    <div class="tool-card-head">
                      <span class="tool-ic"><el-icon><Connection /></el-icon></span>
                      <div>
                        <b>{{ t.displayName || t.toolName }}</b>
                        <small class="mono">{{ t.toolName }} · {{ t.durationMs }}ms</small>
                      </div>
                      <span class="pill" :class="t.requiresApproval ? 'amber' : 'brand'">
                        {{ t.requiresApproval ? '待确认' : '已执行' }}
                      </span>
                    </div>
                    <div class="tool-summary">{{ t.summary }}</div>
                    <div v-if="t.requiresApproval && t.data?.approvalId" class="tool-actions">
                      <el-button size="small" type="primary" @click="approveTool(t)">确认执行</el-button>
                      <el-button size="small" plain @click="rejectTool(t)">驳回</el-button>
                      <span class="tiny dim mono">{{ t.data.approvalId }}</span>
                    </div>
                  </div>
                </div>

                <!-- 引用来源：点击任一条打开受控预览抽屉 -->
                <div v-if="m.citations?.length" class="citations">
                  <div class="cite-title"><el-icon><Link /></el-icon> 引用来源</div>
                  <button v-for="c in m.citations" :key="c.idx" class="cite-chip" @click="openPreview(c)">
                    <span class="cite-idx">[{{ c.idx }}]</span>
                    <span class="cite-doc">{{ c.docName }}</span>
                    <span class="cite-page">p.{{ c.page }}</span>
                    <span class="cite-score">{{ (c.score * 100).toFixed(0) }}%</span>
                  </button>
                </div>

                <!-- 操作条：复制、点赞/点踩（voted 标记已投）、查看轨迹、重新生成 -->
                <div v-if="!m.streaming" class="msg-actions">
                  <button @click="copy(m.content)"><el-icon><CopyDocument /></el-icon> 复制</button>
                  <button :class="{ voted: m.feedback === 'up' }" @click="feedback(m, 'up')">
                    <el-icon><Top /></el-icon> 有帮助
                  </button>
                  <button :class="{ voted: m.feedback === 'down' }" @click="feedback(m, 'down')">
                    <el-icon><Bottom /></el-icon> 需改进
                  </button>
                  <button @click="openTrace(m)"><el-icon><View /></el-icon> 轨迹</button>
                  <button @click="regenerate(m)"><el-icon><RefreshRight /></el-icon> 重新生成</button>
                </div>
              </template>
            </div>
            <div v-if="m.role === 'user'" class="msg-avatar user">{{ session.user?.avatar || 'U' }}</div>
          </div>
        </div>
      </div>

      <!-- 输入区：自适应高度 textarea + 工具按钮 + 发送/停止按钮 -->
      <footer class="composer">
        <div class="composer-box">
          <textarea
            v-model="input"
            rows="1"
            placeholder="向 Agent 提问，或让 it 调用工具完成一项任务…"
            @keydown="onKeydown"
            @input="autoGrow"
            ref="textarea"
          />
          <div class="composer-bar">
            <div class="composer-tools">
              <el-tooltip content="上传附件（演示）" placement="top">
                <button class="c-btn" @click="notify('附件上传已接入 MinIO，演示环境暂未开放')">
                  <el-icon><Paperclip /></el-icon>
                </button>
              </el-tooltip>
              <el-tooltip content="知识库范围" placement="top">
                <button class="c-btn" @click="rightTab = 'context'; rightOpen = true">
                  <el-icon><Collection /></el-icon>
                </button>
              </el-tooltip>
              <span class="c-hint">Enter 发送 · Shift + Enter 换行</span>
            </div>
            <div class="composer-send">
              <span class="token-hint">{{ input.length }} 字</span>
              <button v-if="sending" class="stop-btn" @click="stop">
                <el-icon><VideoPause /></el-icon> 停止
              </button>
              <button v-else class="send-btn" :disabled="!input.trim()" @click="send()">
                <el-icon><Promotion /></el-icon>
              </button>
            </div>
          </div>
        </div>
        <div class="composer-foot">
          <span><span class="dot" /> 回答由 AI 生成，已做引用校验，仅供参考</span>
          <span class="mono">trace · {{ traceId || 'pending' }}</span>
        </div>
      </footer>
    </section>

    <!-- 右栏运行洞察：可折叠，Tab 切换轨迹/引用/上下文 -->
    <aside v-show="rightOpen" class="insight-panel card">
      <div class="insight-head">
        <div>
          <b>运行洞察</b>
          <div class="tiny dim">步骤级可观测 · 实时</div>
        </div>
        <span class="pill brand"><span class="dot pulse" /> LIVE</span>
      </div>
      <div class="insight-tabs">
        <button :class="{ active: rightTab === 'trace' }" @click="rightTab = 'trace'">
          轨迹 <span v-if="traceSteps.length">{{ traceSteps.length }}</span>
        </button>
        <button :class="{ active: rightTab === 'citations' }" @click="rightTab = 'citations'">
          引用 <span v-if="allCitations.length">{{ allCitations.length }}</span>
        </button>
        <button :class="{ active: rightTab === 'context' }" @click="rightTab = 'context'">上下文</button>
      </div>
      <div class="insight-body">
        <!-- Tab1 轨迹：运行元信息 + 规划步骤 + 步骤级轨迹 + 本次用量 -->
        <template v-if="rightTab === 'trace'">
          <div class="run-meta">
            <div class="run-meta-item">
              <span class="dim">模型路由</span>
              <b>{{ usage?.model || routeInfo?.selected || currentAgent?.modelName || '-' }}</b>
            </div>
            <div class="run-meta-item">
              <span class="dim">Prompt</span>
              <b>{{ promptInfo?.version || 'v12' }}<em v-if="promptInfo?.gray"> · 灰度</em></b>
            </div>
            <div class="run-meta-item">
              <span class="dim">TTFT</span>
              <b>{{ usage?.ttftMs ? usage.ttftMs + 'ms' : '-' }}</b>
            </div>
            <div class="run-meta-item">
              <span class="dim">缓存</span>
              <b>{{ cacheHit === null ? '-' : cacheHit ? '命中' : '未命中' }}</b>
            </div>
          </div>

          <!-- 执行计划：意图、复杂度与规划步骤 -->
          <div v-if="plan" class="plan-box">
            <div class="plan-head">
              <span class="pill violet">{{ plan.intent }}</span>
              <span class="tiny dim">复杂度 {{ plan.complexity }}</span>
            </div>
            <div class="plan-steps">
              <div v-for="s in plan.steps" :key="s.id" class="plan-step">
                <span class="ps-dot" />
                <div>
                  <b>{{ s.title }}</b>
                  <small>{{ s.detail }}</small>
                </div>
                <span class="ps-type mono">{{ s.type }}</span>
              </div>
            </div>
          </div>

          <!-- 步骤轨迹：failed/blocked 状态的圆点标红 -->
          <div class="trace-list">
            <div v-if="!traceSteps.length && !plan" class="insight-empty">
              <el-icon><DataLine /></el-icon>
              <span>发起一次对话即可查看完整轨迹</span>
            </div>
            <div v-for="(t, i) in traceSteps" :key="t.id || i" class="trace-item">
              <div class="trace-line">
                <span class="trace-dot" :class="{ failed: t.status === 'failed' || t.status === 'blocked' }" />
                <span class="trace-index mono">{{ String(i + 1).padStart(2, '0') }}</span>
                <div class="trace-main">
                  <div class="trace-name">{{ t.name }}</div>
                  <div class="trace-output">{{ t.output }}</div>
                </div>
                <span class="trace-time mono">{{ t.durationMs }}ms</span>
              </div>
            </div>
          </div>

          <!-- 本次用量：Token、耗时与成本（costMicros 换算为元） -->
          <div v-if="usage" class="usage-box">
            <div class="usage-title">本次用量</div>
            <div class="usage-grid">
              <div><span>输入</span><b>{{ usage.promptTokens }}</b></div>
              <div><span>输出</span><b>{{ usage.completionTokens }}</b></div>
              <div><span>耗时</span><b>{{ usage.latencyMs }}ms</b></div>
              <div><span>成本</span><b>¥{{ (usage.costMicros / 1000000).toFixed(4) }}</b></div>
            </div>
          </div>
        </template>

        <!-- Tab2 引用：检索元信息（耗时/命中数/策略/查询改写）+ 召回片段卡 -->
        <template v-else-if="rightTab === 'citations'">
          <!-- 检索统计：策略为向量 + BM25 混合，rewritten 为改写后的查询 -->
          <div v-if="retrieval" class="retrieval-meta">
            <div class="rm-item"><span class="dim">召回耗时</span><b>{{ retrieval.latencyMs }}ms</b></div>
            <div class="rm-item"><span class="dim">命中片段</span><b>{{ retrieval.chunks?.length }}</b></div>
            <div class="rm-strategy">{{ retrieval.strategy }}</div>
            <div v-if="retrieval.rewritten && retrieval.rewritten !== input" class="rm-rewrite">
              <span class="dim">查询改写</span>{{ retrieval.rewritten }}
            </div>
          </div>
          <!-- 片段列表：显示融合分及向量/BM25 分项得分，点击可预览原文 -->
          <div class="chunk-list">
            <div v-if="!allCitations.length" class="insight-empty">
              <el-icon><Link /></el-icon>
              <span>本次回答暂无引用</span>
            </div>
            <div v-for="(c, i) in displayChunks" :key="i" class="chunk-card" @click="openPreview(c)">
              <div class="chunk-head">
                <span class="cite-idx">[{{ c.idx || i + 1 }}]</span>
                <div class="chunk-doc">
                  <b>{{ c.docName }}</b>
                  <small>{{ c.kbName }} · 第 {{ c.page }} 页</small>
                </div>
                <span class="score-badge">{{ Math.round((c.score || 0) * 100) }}%</span>
              </div>
              <div class="chunk-title">{{ c.title }}</div>
              <div class="chunk-text">{{ c.content || c.snippet }}</div>
              <div class="chunk-scores">
                <span>向量 {{ Math.round((c.vectorScore || 0) * 100) }}%</span>
                <span>BM25 {{ Math.round((c.bm25Score || 0) * 100) }}%</span>
                <span>融合 {{ Math.round((c.score || 0) * 100) }}%</span>
              </div>
            </div>
          </div>
        </template>

        <!-- Tab3 上下文：记忆召回、知识范围、安全护栏与 Agent 配置 -->
        <template v-else>
          <div class="ctx-section">
            <div class="ctx-title"><el-icon><Notebook /></el-icon> 记忆召回</div>
            <div v-if="memoryItems.length" class="memory-list">
              <div v-for="m in memoryItems" :key="m.id" class="memory-item">
                <div class="flex-between">
                  <span class="pill" :class="m.type === '长期记忆' ? 'brand' : 'violet'">{{ m.type }}</span>
                  <span class="tiny dim">{{ m.confidence }}</span>
                </div>
                <div class="memory-content">{{ m.content }}</div>
              </div>
            </div>
            <div v-else class="ctx-empty">本次未召回记忆，对话后将自动沉淀情景记忆。</div>
          </div>

          <div class="ctx-section">
            <div class="ctx-title"><el-icon><Collection /></el-icon> 知识范围</div>
            <div class="kb-chips">
              <span v-for="kb in currentAgent?.kbNames || []" :key="kb" class="pill">{{ kb }}</span>
            </div>
            <div class="ctx-note">检索策略：向量 + BM25 → RRF(k=60) → BGE-Reranker</div>
          </div>

          <div class="ctx-section">
            <div class="ctx-title"><el-icon><Lock /></el-icon> 安全护栏</div>
            <div class="guard-list">
              <span>提示注入检测 <i class="dot" /></span>
              <span>PII 脱敏 <i class="dot" /></span>
              <span>无引用拒答 <i class="dot" /></span>
              <span>写操作 HITL <i class="dot" /></span>
            </div>
          </div>

          <div class="ctx-section">
            <div class="ctx-title"><el-icon><Cpu /></el-icon> Agent 配置</div>
            <div class="config-list">
              <div><span>模型</span><b>{{ currentAgent?.modelName }}</b></div>
              <div><span>温度</span><b>{{ currentAgent?.temperature }}</b></div>
              <div><span>最大步数</span><b>{{ currentAgent?.maxSteps }}</b></div>
              <div><span>工具</span><b>{{ currentAgent?.toolCount }} 个</b></div>
            </div>
          </div>
        </template>
      </div>
    </aside>

    <!-- 受控文档预览抽屉：带水印、有效期与 DLP 提示，内容由 knowledgeApi.preview 覆盖 -->
    <el-drawer v-model="previewOpen" size="min(560px, 94vw)" :with-header="false" class="preview-drawer">
      <div v-if="preview" class="preview">
        <div class="preview-head">
          <div class="preview-ic"><el-icon><Document /></el-icon></div>
          <div class="preview-title">
            <b>{{ preview.name }}</b>
            <small>{{ preview.type }} · {{ preview.size }} · {{ preview.pages }} 页 · {{ preview.kbName || '知识库' }}</small>
          </div>
          <el-button text @click="previewOpen = false"><el-icon><Close /></el-icon></el-button>
        </div>
        <div class="preview-bar">
          <span class="pill brand"><el-icon><Lock /></el-icon> 受控预览</span>
          <span class="tiny dim">水印：{{ preview.watermark }}</span>
          <span class="tiny dim">链接 {{ preview.expireAt }} 过期</span>
        </div>
        <div class="preview-pages">
          <div v-for="(c, i) in preview.chunks || []" :key="i" class="preview-page">
            <div class="page-head">
              <span class="page-no">P.{{ c.page }}</span>
              <span class="page-title">{{ c.title }}</span>
              <span class="pill tiny-pill">{{ c.tokens }} tokens</span>
            </div>
            <div class="page-content">{{ c.content }}</div>
            <div class="page-watermark">华东师范大学 · 内部资料</div>
          </div>
        </div>
        <div class="preview-foot">
          <el-icon><Warning /></el-icon>
          文档受 DLP 保护：禁止下载与打印，访问已记录审计日志。
        </div>
      </div>
    </el-drawer>
  </div>
</template>

<script setup lang="ts">
import { computed, nextTick, onMounted, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Search } from '@element-plus/icons-vue'
import { agentApi, chatApi, knowledgeApi, observabilityApi, systemApi, toolApi } from '@/api'
import { streamChat } from '@/api/http'
import { useSessionStore } from '@/stores/session'
import MarkdownView from '@/components/MarkdownView.vue'
import StatusTag from '@/components/StatusTag.vue'

// 全局会话状态（当前用户信息，用于欢迎语与消息头像）
const session = useSessionStore()

// Agent 列表（下拉选择的数据源）
const agents = ref<any[]>([])
// 可用对话模型列表（仅 type=chat 且 enabled）
const chatModels = ref<any[]>([])
// 会话列表（含标题、Agent、消息数与最后一条消息）
const conversations = ref<any[]>([])
// 当前选中的 Agent ID
const agentId = ref('')
// 当前选中的模型 ID（切换 Agent 时自动同步为该 Agent 默认模型）
const modelId = ref('')
// 当前会话 ID，空字符串代表未落库的新会话
const currentConvId = ref('')
// 当前会话的消息列表：含 content/citations/tools/streaming/latencyMs/tokens 等
const messages = ref<any[]>([])
// 输入框内容
const input = ref('')
// 是否正在流式生成：控制停止按钮与发送禁用
const sending = ref(false)
// 会话搜索关键词
const convKeyword = ref('')
// 小屏下会话栏是否隐藏
const mobileConvHidden = ref(false)
// 右栏运行洞察是否展开
const rightOpen = ref(true)
// 右栏当前 Tab：trace | citations | context
const rightTab = ref('trace')
// 消息滚动容器 DOM 引用
const messageArea = ref<HTMLElement>()
// 输入框 DOM 引用，用于自动增高与聚焦
const textarea = ref<HTMLTextAreaElement>()

// 本次对话的链路 Trace ID
const traceId = ref('')
// 本次对话的执行计划（意图/复杂度/步骤）
const plan = ref<any>(null)
// 本次召回的三层记忆条目
const memoryItems = ref<any[]>([])
// 本次检索信息（策略、耗时、改写、命中片段）
const retrieval = ref<any>(null)
// 本次回答的引用列表
const citations = ref<any[]>([])
// 本次模型用量（Token、耗时、成本）
const usage = ref<any>(null)
// 模型网关路由信息（命中的模型与原因）
const routeInfo = ref<any>(null)
// Prompt 版本与灰度信息
const promptInfo = ref<any>(null)
// 语义缓存是否命中（null 表示未知/未返回）
const cacheHit = ref<boolean | null>(null)
// 步骤级轨迹，用于右栏时间线
const traceSteps = ref<any[]>([])
// 受控预览抽屉是否打开
const previewOpen = ref(false)
// 预览文档数据（名称、类型、页、片段等）
const preview = ref<any>(null)
// 本次对话的工具调用汇总
const toolCalls = ref<any[]>([])
// SSE 请求的中止控制器，停止生成/切换会话时使用
let controller: AbortController | null = null
// 标记消息是否已过期（预留字段，当前未启用）
let staleMessages = false

/** 当前选中的 Agent 对象（用于头部展示与上下文配置） */
const currentAgent = computed(() => agents.value.find((a) => a.id === agentId.value))
/** 问候语：按当前小时返回早上好/下午好/晚上好 */
const greeting = computed(() => {
  const h = new Date().getHours()
  return h < 12 ? '早上好' : h < 18 ? '下午好' : '晚上好'
})

// 空会话页的建议问题：title/desc 用于卡片展示，question 为实际发送内容
const suggestions = [
  { title: '伺服电机复位失败', desc: '驱动器显示 AL.32，如何排查？', question: '伺服电机复位失败，驱动器显示 AL.32，怎么排查？', icon: 'Warning', tone: 'rose' },
  { title: '温控回路 PID 整定', desc: '温度持续振荡，参数怎么调？', question: '温控回路温度一直振荡，PID 参数应该怎么整定？', icon: 'Odometer', tone: 'violet' },
  { title: '统计实训出勤率', desc: '查询机电 2301 本周出勤', question: '帮我统计机电 2301 本周实训课出勤率，并列出缺勤学生。', icon: 'Histogram', tone: 'cyan' },
  { title: '批量生成实训试题', desc: '按大纲生成 5 道考核题', question: '按教学大纲生成 5 道机电一体化实训考核题，难度中等。', icon: 'EditPen', tone: 'amber' }
]

// 模型 ID → 主题色，用于模型下拉的色点标识
const modelColors: Record<string, string> = {
  'qwen2.5-72b-instruct': '#12a085',
  'deepseek-v3': '#6d5ef8',
  'gpt-4.1-mini': '#f59e0b',
  'qwen2.5-32b-instruct': '#0891b2'
}
/** 取模型颜色：未登记的回退灰色 */
const modelColor = (id: string) => modelColors[id] || '#94a3b8'

/** 会话搜索过滤：按标题或最后一条消息模糊匹配，关键词为空时返回全部 */
const filteredConversations = computed(() => {
  const k = convKeyword.value.trim()
  if (!k) return conversations.value
  return conversations.value.filter((c) => c.title.includes(k) || String(c.lastMessage || '').includes(k))
})

/**
 * 会话分组
 * 依据 updatedAt 日期把过滤后的会话分为"今天"与"更早"，空分组不输出
 * 返回：[{ label, items }]
 */
const groupedConversations = computed(() => {
  const groups: { label: string; items: any[] }[] = []
  const today = new Date().toISOString().slice(0, 10)
  const buckets: Record<string, any[]> = { 今天: [], 更早: [] }
  filteredConversations.value.forEach((c) => {
    const day = String(c.updatedAt || '').slice(0, 10)
    if (day === today) buckets['今天'].push(c)
    else buckets['更早'].push(c)
  })
  Object.entries(buckets).forEach(([label, items]) => {
    if (items.length) groups.push({ label, items })
  })
  return groups
})

/** 全部引用：优先用流式 citations，缺省时回退到最近一条助手消息携带的引用 */
const allCitations = computed(() => {
  const list = citations.value.length
    ? citations.value
    : (messages.value.filter((m) => m.role === 'assistant').at(-1)?.citations || [])
  return list
})

/** 右栏展示的片段：有检索结果时以其 chunks 为准（补齐索引），否则使用引用列表 */
const displayChunks = computed(() => {
  if (retrieval.value?.chunks?.length) {
    return retrieval.value.chunks.map((c: any, i: number) => ({ ...c, idx: i + 1 }))
  }
  return allCitations.value
})

/**
 * 时间简短化
 * 入参：t —— ISO/日期时间字符串
 * 返回：仅取 HH:mm，长度不足时原样返回
 */
function shortTime(t?: string) {
  if (!t) return ''
  return t.length > 11 ? t.slice(11, 16) : t
}

/**
 * 重置本次运行洞察的全部实时状态
 * 用途：新会话、切换会话、每次提问前清空上一轮轨迹/引用/用量等，避免串数据
 */
function resetLive() {
  plan.value = null
  memoryItems.value = []
  retrieval.value = null
  citations.value = []
  usage.value = null
  routeInfo.value = null
  promptInfo.value = null
  cacheHit.value = null
  traceSteps.value = []
  toolCalls.value = []
  traceId.value = ''
}

/** Agent 切换回调：把模型选择同步为该 Agent 的默认模型 */
async function onAgentChange() {
  const agent = currentAgent.value
  if (agent) {
    modelId.value = agent.modelId
  }
}

/**
 * 选择/加载历史会话
 * 入参：id —— 会话 ID
 * 逻辑：生成中禁止切换；重置实时状态后拉取会话详情，写入消息与历史轨迹并同步 Agent，
 *       最后滚动到底部。
 */
async function selectConversation(id: string) {
  if (sending.value) {
    ElMessage.warning('正在生成回答，请稍候')
    return
  }
  currentConvId.value = id
  resetLive()
  const detail: any = await chatApi.detail(id)
  messages.value = (detail.messages || []).map((m: any) => ({ ...m, tools: [] }))
  traceSteps.value = detail.trace || []
  if (detail.agentId) agentId.value = detail.agentId
  scrollToBottom()
}

/** 新建会话：若正在生成先停止，清空会话状态并聚焦输入框 */
function newChat() {
  if (sending.value) stop()
  currentConvId.value = ''
  messages.value = []
  input.value = ''
  resetLive()
  nextTick(() => textarea.value?.focus())
}

/**
 * 发送提问并接收 SSE 流式回答
 * 入参：question —— 可选，来自建议卡片；缺省读取输入框
 * 逻辑：校验空值与 Agent；先插入用户消息与占位的助手消息（streaming=true），
 *       再通过 streamChat 建立 SSE，按事件类型逐步回填内容与洞察数据；
 *       失败时在回答末尾追加错误提示，finally 统一复位流状态。
 * 状态变化：messages / sending / 各 live* 状态 / traceId / currentConvId
 */
async function send(question?: string) {
  const q = (question ?? input.value).trim()
  if (!q || sending.value) return
  if (!agentId.value) {
    ElMessage.warning('请选择 Agent')
    return
  }
  sending.value = true
  resetLive()
  input.value = ''
  if (textarea.value) textarea.value.style.height = 'auto'

  messages.value.push({
    id: 'local-user-' + Date.now(),
    role: 'user',
    content: q,
    createdAt: new Date().toISOString().replace('T', ' ').slice(0, 19)
  })
  messages.value.push({
    id: 'local-assistant-' + Date.now(),
    role: 'assistant',
    content: '',
    citations: [],
    tools: [],
    streaming: true,
    createdAt: new Date().toISOString().replace('T', ' ').slice(0, 19)
  })
  const assistant = messages.value[messages.value.length - 1]
  assistant.tools = []
  scrollToBottom()

  // 创建中止控制器，供"停止生成"或异常场景中断 SSE 连接
  controller = new AbortController()
  try {
    // 建立 SSE 流：按事件类型分流处理（元信息/记忆/规划/Prompt/检索/工具/路由/缓存/增量/引用/用量/错误/结束）
    await streamChat(
      {
        conversationId: currentConvId.value || undefined,
        agentId: agentId.value,
        modelId: modelId.value || undefined,
        question: q
      },
      {
        // meta：回填会话 ID 与 traceId（新会话在首轮后被后端落库）
        meta: (d) => {
          currentConvId.value = d.conversationId
          traceId.value = d.traceId
          assistant.createdAt = new Date().toISOString().replace('T', ' ').slice(0, 19)
        },
        // memory：三层记忆召回结果，写入右栏"上下文"
        memory: (d) => {
          memoryItems.value = d.items || []
        },
        // plan：意图识别与执行规划，同时插入一条规划轨迹
        plan: (d) => {
          plan.value = d
          traceSteps.value.push({
            id: 'live-plan',
            name: '意图识别与规划',
            output: `${d.intent} / ${d.complexity}`,
            durationMs: 6,
            status: 'success',
            type: 'PLAN'
          })
        },
        // prompt：当前 Prompt 版本与灰度标记
        prompt: (d) => {
          promptInfo.value = d
        },
        // retrieval：混合检索结果与策略，插入检索轨迹
        retrieval: (d) => {
          retrieval.value = d
          traceSteps.value.push({
            id: 'live-retrieval',
            name: '混合检索 · ' + (d.chunks?.length || 0) + ' 条命中',
            output: d.strategy,
            durationMs: d.latencyMs,
            status: 'success',
            type: 'RETRIEVAL'
          })
        },
        // tool：MCP 工具调用；requiresApproval 的写操作需用户在消息卡中确认
        tool: (d) => {
          assistant.tools.push(d)
          toolCalls.value.push(d)
          traceSteps.value.push({
            id: 'live-tool-' + (d.step || Date.now()),
            name: 'MCP · ' + (d.displayName || d.toolName),
            output: d.summary,
            durationMs: d.durationMs,
            status: d.success ? 'success' : 'failed',
            type: 'TOOL'
          })
        },
        // route：模型网关路由决策（命中模型与原因）
        route: (d) => {
          routeInfo.value = d
          traceSteps.value.push({
            id: 'live-route',
            name: '模型网关路由',
            output: `${d.selected} · ${d.reason}`,
            durationMs: 8,
            status: 'success',
            type: 'ROUTE'
          })
        },
        // cache：语义缓存命中情况
        cache: (d) => {
          cacheHit.value = d.hit
        },
        // delta：增量文本，持续追加到助手消息并跟随滚动
        delta: (d) => {
          assistant.content += d.text
          scrollToBottom()
        },
        // citations：回答完成后下发的引用列表，同步到消息与右栏
        citations: (d) => {
          citations.value = d
          assistant.citations = d
        },
        // usage：Token 与耗时统计，回填到消息徽标与右栏用量
        usage: (d) => {
          usage.value = d
          assistant.tokens = d.totalTokens
          assistant.latencyMs = d.latencyMs
        },
        // error：流内错误，以引用块形式追加到回答末尾
        error: (d) => {
          assistant.content += `\n\n> 生成失败：${d.message}`
        },
        // done：收尾，回填正式消息 ID/反馈位，异步拉取完整轨迹并刷新会话列表
        done: (d) => {
          assistant.id = d.messageId
          assistant.streaming = false
          assistant.traceId = d.traceId
          assistant.feedback = null
          traceId.value = d.traceId
          if (d.traceId) {
            observabilityApi
              .traceDetail(d.traceId)
              .then((list: any) => {
                if (list?.length) traceSteps.value = list
              })
              .catch(() => {})
          }
          refreshConversations()
        }
      },
      controller.signal
    )
  // 非主动中止的异常：在回答中追加失败提示并弹出错误消息
  } catch (error: any) {
    if (error?.name !== 'AbortError') {
      assistant.content +=
        assistant.content ? '\n\n> 连接中断，请重试。' : '抱歉，本次请求未能完成，请稍后重试。'
      ElMessage.error(error?.message || '对话失败')
    }
  } finally {
    assistant.streaming = false
    sending.value = false
    controller = null
    scrollToBottom()
  }
}

/** 停止生成：中止 SSE 并复位发送/流式状态，保留已生成内容 */
function stop() {
  controller?.abort()
  controller = null
  sending.value = false
  const last = messages.value.filter((m) => m.role === 'assistant').at(-1)
  if (last) last.streaming = false
  ElMessage.info('已停止生成')
}

/** 刷新会话列表：失败静默忽略，避免打断对话 */
async function refreshConversations() {
  try {
    conversations.value = await chatApi.conversations()
  } catch {
    // 忽略刷新失败
  }
}

/**
 * 提交消息反馈
 * 入参：m —— 消息对象；value —— 'up' | 'down'
 * 说明：本地未落库的临时消息（local- 前缀）不提交；先乐观更新 voted 状态再请求
 */
async function feedback(m: any, value: string) {
  if (!m.id || String(m.id).startsWith('local-')) return
  m.feedback = value
  try {
    await chatApi.feedback(m.id, value)
    ElMessage.success(value === 'up' ? '感谢反馈，已记录' : '已记录，我们会持续优化')
  } catch {
    // 错误已提示
  }
}

/** 复制回答内容到剪贴板，按 Promise 结果提示成功或失败 */
function copy(text: string) {
  navigator.clipboard?.writeText(text).then(
    () => ElMessage.success('已复制'),
    () => ElMessage.warning('复制失败')
  )
}

/**
 * 重新生成
 * 入参：m —— 目标助手消息
 * 逻辑：向前查找最近一条用户消息，以其内容重新发起提问
 */
function regenerate(m: any) {
  const index = messages.value.indexOf(m)
  const prev = [...messages.value.slice(0, index)].reverse().find((x) => x.role === 'user')
  if (prev) send(prev.content)
}

/** 打开轨迹：切到右栏 trace Tab 并展开面板 */
function onTrace(m: any) {
  rightTab.value = 'trace'
  rightOpen.value = true
}
/** 打开轨迹（消息操作条入口），复用 onTrace */
function openTrace(m: any) {
  onTrace(m)
}

/**
 * 打开受控文档预览
 * 入参：c —— 引用/片段对象（需含 docId）
 * 逻辑：先用已有信息填充预览抽屉以保证即时响应，再请求 knowledgeApi.preview 覆盖为真实内容（最多 4 段）；
 *       请求失败时保留占位数据。
 */
function openPreview(c: any) {
  if (!c?.docId) return
  previewOpen.value = true
  preview.value = {
    name: c.docName,
    type: 'PDF',
    size: '受控文档',
    pages: c.page,
    kbName: c.kbName,
    watermark: '华东师范大学 · 内部资料',
    expireAt: '15 分钟后',
    chunks: [
      {
        page: c.page,
        title: c.title,
        tokens: 120,
        content: c.content || c.snippet
      }
    ]
  }
  knowledgeApi
    .preview(c.docId)
    .then((data: any) => {
      preview.value = { ...data, chunks: (data.chunks || []).slice(0, 4) }
    })
    .catch(() => {})
}

/**
 * 确认工具写操作（HITL）
 * 入参：t —— 工具调用对象，需携带 data.approvalId
 * 状态变化：审批通过后清除 requiresApproval 标记并更新摘要
 */
async function approveTool(t: any) {
  const approvalId = t.data?.approvalId
  if (!approvalId) return
  const result: any = await toolApi.approve(approvalId, true)
  t.requiresApproval = false
  t.summary = result?.summary || '已确认执行'
  ElMessage.success('写操作已确认并执行')
}
/** 驳回工具写操作：同上但 approval 传 false，摘要标记为未执行 */
async function rejectTool(t: any) {
  const approvalId = t.data?.approvalId
  if (!approvalId) return
  await toolApi.approve(approvalId, false)
  t.requiresApproval = false
  t.summary = '已驳回，操作未执行'
  ElMessage.info('已驳回该写操作')
}

/**
 * 点击正文引用角标
 * 入参：idx —— 引用序号
 * 逻辑：切到右栏引用 Tab 并尝试打开对应文档预览
 */
function onCite(idx: number) {
  rightTab.value = 'citations'
  rightOpen.value = true
  const c = allCitations.value.find((x: any) => x.idx === idx)
  if (c) openPreview(c)
}

/**
 * 输入框按键处理
 * 规则：Enter 直接发送；Shift+Enter 换行；输入法组合态（isComposing）不拦截
 */
function onKeydown(e: KeyboardEvent) {
  if (e.key === 'Enter' && !e.shiftKey && !e.isComposing) {
    e.preventDefault()
    send()
  }
}

/** 输入框自适应高度：随内容增高，最高 160px */
function autoGrow() {
  const el = textarea.value
  if (!el) return
  el.style.height = 'auto'
  el.style.height = Math.min(el.scrollHeight, 160) + 'px'
}

/** 滚动消息区到底部：在 nextTick 后执行，确保新内容已渲染 */
function scrollToBottom() {
  nextTick(() => {
    const el = messageArea.value
    if (el) el.scrollTop = el.scrollHeight
  })
}

/** 轻提示封装：用于演示未开放功能 */
function notify(msg: string) {
  ElMessage.info(msg)
}

/**
 * 会话下拉菜单命令处理
 * 入参：cmd —— 'delete' | 'rename'；c —— 目标会话
 * 逻辑：删除需二次确认，成功后若删除的是当前会话则新建空会话，并刷新列表；重命名暂未开放。
 */
async function onConvCommand(cmd: string, c: any) {
  if (cmd === 'delete') {
    await ElMessageBox.confirm(`确认删除会话「${c.title}」？该操作不可恢复。`, '删除会话', {
      type: 'warning',
      confirmButtonText: '删除',
      cancelButtonText: '取消'
    })
    await chatApi.remove(c.id)
    ElMessage.success('会话已删除')
    if (currentConvId.value === c.id) newChat()
    refreshConversations()
  } else if (cmd === 'rename') {
    ElMessage.info('重命名功能可在会话详情中配置')
  }
}

// 页面挂载：并行加载 Agent 与模型列表，默认选首个 Agent 及其模型，并自动打开最近会话
onMounted(async () => {
  try {
    const [agentList, modelList] = await Promise.all([agentApi.list(), systemApi.models()])
    agents.value = agentList || []
    chatModels.value = (modelList || []).filter((m: any) => m.type === 'chat' && m.enabled)
    if (agents.value.length) {
      agentId.value = agents.value[0].id
      modelId.value = agents.value[0].modelId
    }
    conversations.value = await chatApi.conversations()
    if (conversations.value.length) {
      await selectConversation(conversations.value[0].id)
    }
  } catch {
    // 错误已提示
  }
})
</script>

<style scoped>
/* 对话工作台样式：左会话栏 + 中对话区 + 右洞察栏 三栏布局 */
.chat-page {
  display: flex;
  gap: 16px;
  padding: 18px 22px 22px;
  height: calc(100vh - var(--topbar-height));
  min-height: 620px;
  animation: fade-up 0.4s ease;
}
/* 左栏会话面板：固定宽度、纵向 flex，hidden 类用于小屏收起 */
.conv-panel {
  width: 268px;
  flex: none;
  display: flex;
  flex-direction: column;
  overflow: hidden;
}
.conv-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 16px 16px 10px;
}
.conv-title {
  display: flex;
  align-items: center;
  gap: 8px;
  font-size: 14px;
}
.new-chat {
  width: 30px;
  height: 30px;
  border-radius: 8px;
  border: none;
  background: linear-gradient(135deg, #0e7c66, #12a085);
  color: #fff;
  display: flex;
  align-items: center;
  justify-content: center;
  cursor: pointer;
  box-shadow: 0 5px 14px rgba(18, 160, 133, 0.28);
}
.conv-search {
  padding: 0 14px 8px;
}
.conv-list {
  flex: 1;
  overflow-y: auto;
  padding: 2px 10px 8px;
}
.conv-group {
  font-size: 10px;
  color: var(--text-3);
  padding: 10px 8px 5px;
  letter-spacing: 0.06em;
  font-weight: 600;
}
.conv-item {
  position: relative;
  display: flex;
  gap: 9px;
  padding: 10px 9px;
  border-radius: 10px;
  cursor: pointer;
  transition: background 0.18s ease;
}
.conv-item:hover {
  background: var(--bg-soft);
}
.conv-item.active {
  background: var(--brand-50);
}
html.dark .conv-item.active {
  background: rgba(18, 160, 133, 0.12);
}
.conv-icon {
  width: 30px;
  height: 30px;
  border-radius: 8px;
  background: var(--bg-soft);
  color: var(--text-2);
  display: flex;
  align-items: center;
  justify-content: center;
  font-size: 14px;
  flex: none;
}
.conv-item.active .conv-icon {
  background: var(--bg-card);
  color: var(--brand-600);
}
.conv-body {
  flex: 1;
  min-width: 0;
}
.conv-name {
  font-size: 12.5px;
  font-weight: 600;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}
.conv-meta {
  display: flex;
  gap: 4px;
  font-size: 9.5px;
  color: var(--text-3);
  margin-top: 2px;
}
.conv-last {
  font-size: 10.5px;
  color: var(--text-3);
  margin-top: 3px;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}
.conv-more {
  position: absolute;
  right: 6px;
  top: 7px;
  width: 22px;
  height: 22px;
  border: none;
  border-radius: 6px;
  background: var(--bg-card);
  color: var(--text-3);
  cursor: pointer;
  opacity: 0;
  display: flex;
  align-items: center;
  justify-content: center;
}
.conv-item:hover .conv-more {
  opacity: 1;
}
.conv-empty {
  padding: 46px 16px;
  text-align: center;
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 6px;
  color: var(--text-3);
  font-size: 12px;
}
.conv-empty .el-icon {
  font-size: 28px;
  opacity: 0.45;
}
.conv-empty small {
  font-size: 10px;
  opacity: 0.8;
}
.conv-foot {
  display: flex;
  align-items: center;
  gap: 7px;
  padding: 10px 16px 14px;
  border-top: 1px solid var(--border);
  font-size: 10px;
  color: var(--text-3);
}
/* 中间对话主区：头部 + 消息区 + 输入区 三段纵向布局 */
.chat-main {
  flex: 1;
  min-width: 0;
  display: flex;
  flex-direction: column;
  overflow: hidden;
}
.chat-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  padding: 12px 18px;
  border-bottom: 1px solid var(--border);
}
.head-left,
.head-right {
  display: flex;
  align-items: center;
  gap: 10px;
  min-width: 0;
}
.agent-select {
  width: 190px;
}
.agent-mini {
  width: 22px;
  height: 22px;
  border-radius: 7px;
  background: linear-gradient(135deg, rgba(18, 160, 133, 0.18), rgba(109, 94, 248, 0.16));
  color: var(--brand-600);
  display: inline-flex;
  align-items: center;
  justify-content: center;
  font-size: 10px;
  font-weight: 700;
  margin-right: 2px;
  flex: none;
}
.agent-option {
  display: flex;
  align-items: center;
  gap: 9px;
  padding: 4px 0;
}
.agent-option div {
  display: flex;
  flex-direction: column;
  flex: 1;
}
.agent-option b {
  font-size: 12.5px;
}
.agent-option small {
  font-size: 10px;
  color: var(--text-3);
}
.agent-meta {
  display: flex;
  align-items: center;
  gap: 7px;
  font-size: 11px;
  color: var(--text-3);
  white-space: nowrap;
}
.divider-v {
  width: 1px;
  height: 12px;
  background: var(--border);
}
.model-select {
  width: 178px;
}
.model-option {
  display: flex;
  align-items: center;
  gap: 7px;
  font-size: 12px;
}
.model-dot {
  width: 7px;
  height: 7px;
  border-radius: 3px;
}
.model-option small {
  margin-left: auto;
  font-size: 10px;
  color: var(--text-3);
}
.icon-btn {
  width: 32px;
  height: 32px;
  border-radius: 9px;
  border: 1px solid transparent;
  background: transparent;
  color: var(--text-2);
  display: flex;
  align-items: center;
  justify-content: center;
  cursor: pointer;
  font-size: 15px;
}
.icon-btn:hover,
.icon-btn.active {
  background: var(--bg-soft);
  border-color: var(--border);
  color: var(--text-1);
}
.mobile-conv-btn {
  display: none;
}
/* 消息滚动区：独立滚动，流式输出时由脚本控制 scrollTop */
.message-area {
  flex: 1;
  overflow-y: auto;
  padding: 26px 28px 10px;
  scroll-behavior: smooth;
}
/* 空会话欢迎态：居中排布光球、问候语、建议卡与能力标签 */
.chat-empty {
  height: 100%;
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  text-align: center;
  padding: 10px 20px;
}
/* 欢迎光球：中心渐变球体，外圈两层光环错峰扩散 */
.orb {
  width: 82px;
  height: 82px;
  position: relative;
  display: flex;
  align-items: center;
  justify-content: center;
  margin-bottom: 18px;
}
.orb-core {
  width: 54px;
  height: 54px;
  border-radius: 17px;
  background: linear-gradient(135deg, #0e7c66, #12a085 55%, #6d5ef8);
  color: #fff;
  display: flex;
  align-items: center;
  justify-content: center;
  font-weight: 800;
  font-size: 16px;
  letter-spacing: -0.03em;
  box-shadow: 0 14px 34px rgba(18, 160, 133, 0.32);
  z-index: 2;
}
/* 光环：ripple 动画持续扩散淡出，r1/r2 通过延迟错峰 */
.orb-ring {
  position: absolute;
  border-radius: 50%;
  border: 1px solid rgba(18, 160, 133, 0.24);
  animation: ripple 3.4s ease-out infinite;
}
.orb-ring.r1 {
  width: 82px;
  height: 82px;
}
.orb-ring.r2 {
  width: 82px;
  height: 82px;
  animation-delay: 1.7s;
}
.chat-empty h2 {
  margin: 0;
  font-size: 22px;
  font-weight: 720;
  letter-spacing: -0.03em;
}
.chat-empty p {
  margin: 9px 0 22px;
  font-size: 12.5px;
  color: var(--text-2);
}
.chat-empty p b {
  color: var(--brand-600);
}
.suggest-grid {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 10px;
  width: 100%;
  max-width: 580px;
}
/* 建议问题卡：悬停上浮高亮 */
.suggest-card {
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 11px 12px;
  border-radius: 12px;
  border: 1px solid var(--border);
  background: var(--bg-card);
  cursor: pointer;
  text-align: left;
  transition: all 0.2s ease;
  font-family: var(--font-sans);
}
.suggest-card:hover {
  border-color: var(--brand-300);
  box-shadow: 0 8px 22px rgba(18, 160, 133, 0.08);
  transform: translateY(-1px);
}
.suggest-icon {
  width: 32px;
  height: 32px;
  border-radius: 9px;
  display: flex;
  align-items: center;
  justify-content: center;
  flex: none;
  background: rgba(18, 160, 133, 0.1);
  color: var(--brand-600);
  font-size: 15px;
}
.suggest-icon.violet {
  background: rgba(109, 94, 248, 0.1);
  color: #5b4be0;
}
.suggest-icon.cyan {
  background: rgba(8, 145, 178, 0.1);
  color: #0e7490;
}
.suggest-icon.amber {
  background: rgba(245, 158, 11, 0.12);
  color: #b45309;
}
.suggest-icon.rose {
  background: rgba(244, 63, 94, 0.1);
  color: #be123c;
}
.suggest-text {
  flex: 1;
  display: flex;
  flex-direction: column;
  min-width: 0;
}
.suggest-text b {
  font-size: 12px;
}
.suggest-text small {
  font-size: 10px;
  color: var(--text-3);
  margin-top: 2px;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}
.suggest-arrow {
  color: var(--text-3);
  font-size: 12px;
}
.capability-row {
  display: flex;
  gap: 18px;
  margin-top: 24px;
  font-size: 10.5px;
  color: var(--text-3);
  flex-wrap: wrap;
  justify-content: center;
}
.capability-row span {
  display: flex;
  align-items: center;
  gap: 5px;
}
.messages {
  display: flex;
  flex-direction: column;
  gap: 22px;
}
/* 单条消息：user 角色通过 flex-direction 反转实现左右分列 */
.msg {
  display: flex;
  gap: 11px;
  animation: fade-up 0.25s ease;
}
.msg.user {
  justify-content: flex-end;
}
.msg-avatar {
  width: 32px;
  height: 32px;
  border-radius: 10px;
  background: linear-gradient(135deg, #0e7c66, #12a085);
  color: #fff;
  display: flex;
  align-items: center;
  justify-content: center;
  font-size: 11px;
  font-weight: 700;
  flex: none;
  margin-top: 2px;
}
.msg-avatar.user {
  background: linear-gradient(135deg, #475569, #1e293b);
}
.msg-main {
  max-width: min(760px, 84%);
  min-width: 0;
}
.msg.user .msg-main {
  max-width: min(620px, 78%);
  display: flex;
  flex-direction: column;
  align-items: flex-end;
}
.msg-head {
  display: flex;
  align-items: center;
  gap: 8px;
  margin-bottom: 6px;
}
.msg-head b {
  font-size: 12px;
}
.msg-time {
  font-size: 10px;
  color: var(--text-3);
}
.tiny-pill {
  height: 18px;
  padding: 0 6px;
  font-size: 9.5px;
  color: var(--text-3);
}
.user-bubble {
  padding: 11px 15px;
  border-radius: 14px 14px 4px 14px;
  background: linear-gradient(135deg, #0e7c66, #12a085);
  color: #fff;
  font-size: 13.5px;
  line-height: 1.7;
  box-shadow: 0 6px 18px rgba(18, 160, 133, 0.2);
  white-space: pre-wrap;
}
/* 思考态：三点循环闪烁 + 说明文字 */
.thinking {
  display: flex;
  align-items: center;
  gap: 5px;
  padding: 12px 14px;
  background: var(--bg-soft);
  border-radius: 12px;
  border: 1px solid var(--border);
}
.thinking span {
  width: 6px;
  height: 6px;
  border-radius: 50%;
  background: var(--brand-500);
  animation: blink 1.2s infinite;
}
.thinking span:nth-child(2) {
  animation-delay: 0.2s;
}
.thinking span:nth-child(3) {
  animation-delay: 0.4s;
}
.thinking em {
  font-style: normal;
  font-size: 12px;
  color: var(--text-3);
  margin-left: 6px;
}
/* 思考点闪烁动画 */
@keyframes blink {
  0%,
  80%,
  100% {
    opacity: 0.25;
    transform: translateY(0);
  }
  40% {
    opacity: 1;
    transform: translateY(-2px);
  }
}
/* 欢迎光球光环扩散动画：由小放大并淡出 */
@keyframes ripple {
  0% {
    transform: scale(0.72);
    opacity: 0.7;
  }
  100% {
    transform: scale(1.6);
    opacity: 0;
  }
}
/* 流式输出光标：跟随内容末尾闪烁 */
.cursor {
  display: inline-block;
  width: 7px;
  height: 15px;
  background: var(--brand-500);
  border-radius: 2px;
  margin-left: 3px;
  vertical-align: -2px;
  animation: caret 0.9s steps(2) infinite;
}
/* 光标闪烁动画 */
@keyframes caret {
  0%,
  50% {
    opacity: 1;
  }
  51%,
  100% {
    opacity: 0;
  }
}
/* 工具调用卡容器：多条工具纵向排列 */
.tool-cards {
  display: flex;
  flex-direction: column;
  gap: 8px;
  margin-top: 12px;
}
/* 单个工具卡：pending 类表示等待 HITL 确认的写操作 */
.tool-card {
  border: 1px solid var(--border);
  border-radius: 11px;
  padding: 10px 12px;
  background: var(--bg-soft);
}
.tool-card.pending {
  border-color: rgba(245, 158, 11, 0.35);
  background: rgba(245, 158, 11, 0.05);
}
.tool-card-head {
  display: flex;
  align-items: center;
  gap: 9px;
}
.tool-ic {
  width: 28px;
  height: 28px;
  border-radius: 8px;
  background: rgba(109, 94, 248, 0.1);
  color: #5b4be0;
  display: flex;
  align-items: center;
  justify-content: center;
  font-size: 13px;
}
.tool-card-head div {
  flex: 1;
  display: flex;
  flex-direction: column;
}
.tool-card-head b {
  font-size: 11.5px;
}
.tool-card-head small {
  font-size: 9.5px;
  color: var(--text-3);
}
.tool-summary {
  font-size: 11px;
  color: var(--text-2);
  margin-top: 7px;
  line-height: 1.55;
}
.tool-actions {
  display: flex;
  align-items: center;
  gap: 8px;
  margin-top: 9px;
}
/* 引用来源区：可点击的引用胶囊，展示页码与相关度 */
.citations {
  margin-top: 13px;
  padding-top: 11px;
  border-top: 1px dashed var(--border);
}
.cite-title {
  display: flex;
  align-items: center;
  gap: 5px;
  font-size: 10.5px;
  color: var(--text-3);
  margin-bottom: 7px;
}
.cite-chip {
  display: inline-flex;
  align-items: center;
  gap: 5px;
  margin: 0 6px 6px 0;
  padding: 4px 8px;
  border-radius: 7px;
  border: 1px solid var(--border);
  background: var(--bg-soft);
  cursor: pointer;
  max-width: 100%;
  font-family: var(--font-sans);
  transition: border-color 0.18s ease;
}
.cite-chip:hover {
  border-color: var(--brand-300);
}
.cite-idx {
  color: var(--brand-600);
  font-weight: 700;
  font-size: 10.5px;
}
.cite-doc {
  font-size: 10.5px;
  color: var(--text-2);
  max-width: 190px;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}
.cite-page,
.cite-score {
  font-size: 9.5px;
  color: var(--text-3);
}
.msg-actions {
  display: flex;
  gap: 2px;
  margin-top: 9px;
  opacity: 0.7;
  transition: opacity 0.2s ease;
}
.msg:hover .msg-actions {
  opacity: 1;
}
.msg-actions button {
  display: flex;
  align-items: center;
  gap: 4px;
  height: 26px;
  padding: 0 8px;
  border: none;
  border-radius: 6px;
  background: transparent;
  color: var(--text-3);
  font-size: 10.5px;
  cursor: pointer;
  font-family: var(--font-sans);
}
.msg-actions button:hover {
  background: var(--bg-soft);
  color: var(--text-1);
}
.msg-actions button.voted {
  color: var(--brand-600);
  background: var(--brand-50);
}
/* 输入区：底部固定，输入框 + 工具条 + 发送/停止按钮 */
.composer {
  padding: 10px 18px 12px;
  border-top: 1px solid var(--border);
}
.composer-box {
  border: 1px solid var(--border-strong);
  border-radius: 14px;
  background: var(--bg-card);
  padding: 10px 12px 8px;
  transition: border-color 0.2s ease, box-shadow 0.2s ease;
}
.composer-box:focus-within {
  border-color: var(--brand-400);
  box-shadow: 0 0 0 4px rgba(18, 160, 133, 0.08);
}
.composer-box textarea {
  width: 100%;
  border: none;
  outline: none;
  resize: none;
  background: transparent;
  font-family: var(--font-sans);
  font-size: 13px;
  line-height: 1.65;
  color: var(--text-1);
  max-height: 160px;
}
.composer-box textarea::placeholder {
  color: var(--text-3);
}
.composer-bar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 10px;
  margin-top: 6px;
}
.composer-tools {
  display: flex;
  align-items: center;
  gap: 4px;
}
.c-btn {
  width: 26px;
  height: 26px;
  border: none;
  border-radius: 7px;
  background: transparent;
  color: var(--text-3);
  cursor: pointer;
  display: flex;
  align-items: center;
  justify-content: center;
}
.c-btn:hover {
  background: var(--bg-soft);
  color: var(--text-1);
}
.c-hint {
  font-size: 9.5px;
  color: var(--text-3);
  margin-left: 4px;
}
.composer-send {
  display: flex;
  align-items: center;
  gap: 10px;
}
.token-hint {
  font-size: 9.5px;
  color: var(--text-3);
  font-family: var(--font-mono);
}
.send-btn {
  width: 32px;
  height: 32px;
  border: none;
  border-radius: 9px;
  background: linear-gradient(135deg, #0e7c66, #12a085);
  color: #fff;
  display: flex;
  align-items: center;
  justify-content: center;
  font-size: 15px;
  cursor: pointer;
  transition: opacity 0.2s ease, transform 0.15s ease;
  box-shadow: 0 5px 14px rgba(18, 160, 133, 0.25);
}
.send-btn:disabled {
  opacity: 0.4;
  cursor: not-allowed;
  box-shadow: none;
}
.send-btn:not(:disabled):hover {
  transform: translateY(-1px);
}
.stop-btn {
  display: flex;
  align-items: center;
  gap: 5px;
  height: 30px;
  padding: 0 12px;
  border-radius: 9px;
  border: 1px solid var(--border-strong);
  background: var(--bg-card);
  color: var(--text-2);
  font-size: 11px;
  cursor: pointer;
  font-family: var(--font-sans);
}
.composer-foot {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 10px;
  margin-top: 7px;
  font-size: 9.5px;
  color: var(--text-3);
}
.composer-foot span {
  display: flex;
  align-items: center;
  gap: 5px;
}
/* 右栏运行洞察面板：固定 328px，纵向排列头部/Tab/内容 */
.insight-panel {
  width: 328px;
  flex: none;
  display: flex;
  flex-direction: column;
  overflow: hidden;
}
.insight-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 14px 16px 10px;
}
.insight-head b {
  font-size: 13.5px;
}
.insight-tabs {
  display: flex;
  gap: 2px;
  padding: 0 12px;
  border-bottom: 1px solid var(--border);
}
.insight-tabs button {
  flex: 1;
  height: 34px;
  border: none;
  background: transparent;
  font-size: 11.5px;
  color: var(--text-2);
  cursor: pointer;
  position: relative;
  font-family: var(--font-sans);
}
.insight-tabs button.active {
  color: var(--brand-600);
  font-weight: 600;
}
.insight-tabs button.active::after {
  content: '';
  position: absolute;
  left: 20%;
  right: 20%;
  bottom: -1px;
  height: 2px;
  border-radius: 2px 2px 0 0;
  background: var(--brand-500);
}
.insight-tabs button span {
  margin-left: 3px;
  font-size: 9px;
  background: var(--bg-soft);
  padding: 1px 4px;
  border-radius: 4px;
}
.insight-body {
  flex: 1;
  overflow-y: auto;
  padding: 12px 14px 18px;
}
.run-meta {
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: 6px;
  margin-bottom: 12px;
}
.run-meta-item {
  padding: 8px 10px;
  border-radius: 9px;
  background: var(--bg-soft);
  border: 1px solid var(--border);
  display: flex;
  flex-direction: column;
  gap: 3px;
}
.run-meta-item span {
  font-size: 9.5px;
}
.run-meta-item b {
  font-size: 11px;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}
.run-meta-item em {
  font-style: normal;
  color: var(--violet-500);
}
.plan-box {
  border: 1px solid var(--border);
  border-radius: 11px;
  padding: 10px 11px;
  margin-bottom: 12px;
  background: linear-gradient(145deg, rgba(109, 94, 248, 0.045), transparent);
}
.plan-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: 8px;
}
.plan-step {
  display: flex;
  gap: 8px;
  padding: 5px 0;
  align-items: flex-start;
}
.ps-dot {
  width: 5px;
  height: 5px;
  border-radius: 50%;
  background: var(--violet-500);
  margin-top: 5px;
  flex: none;
}
.plan-step div {
  flex: 1;
  min-width: 0;
}
.plan-step b {
  display: block;
  font-size: 10.5px;
  font-weight: 600;
}
.plan-step small {
  display: block;
  font-size: 9.5px;
  color: var(--text-3);
  line-height: 1.5;
  margin-top: 2px;
}
.ps-type {
  font-size: 8px;
  color: var(--text-3);
  padding-top: 2px;
}
/* 步骤轨迹列表：每项含状态点、序号、名称、输出与耗时 */
.trace-list {
  display: flex;
  flex-direction: column;
}
.trace-item {
  padding: 5px 0;
}
.trace-line {
  display: flex;
  gap: 7px;
  align-items: flex-start;
}
.trace-dot {
  width: 6px;
  height: 6px;
  border-radius: 50%;
  background: var(--brand-400);
  margin-top: 6px;
  flex: none;
}
.trace-dot.failed {
  background: var(--rose-500);
}
.trace-index {
  font-size: 9px;
  color: var(--text-3);
  padding-top: 3px;
  width: 16px;
}
.trace-main {
  flex: 1;
  min-width: 0;
}
.trace-name {
  font-size: 10.5px;
  font-weight: 600;
}
.trace-output {
  font-size: 9.5px;
  color: var(--text-3);
  margin-top: 2px;
  line-height: 1.5;
  display: -webkit-box;
  -webkit-line-clamp: 2;
  -webkit-box-orient: vertical;
  overflow: hidden;
}
.trace-time {
  font-size: 8.5px;
  color: var(--text-3);
  padding-top: 3px;
}
.usage-box {
  margin-top: 12px;
  padding: 10px 11px;
  border-radius: 10px;
  background: var(--bg-soft);
  border: 1px solid var(--border);
}
.usage-title {
  font-size: 10px;
  color: var(--text-3);
  margin-bottom: 7px;
}
.usage-grid {
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: 7px;
}
.usage-grid div {
  display: flex;
  justify-content: space-between;
  font-size: 10px;
}
.usage-grid span {
  color: var(--text-3);
}
.retrieval-meta {
  padding: 9px 10px;
  border-radius: 10px;
  background: var(--bg-soft);
  border: 1px solid var(--border);
  margin-bottom: 10px;
}
.rm-item {
  display: flex;
  justify-content: space-between;
  font-size: 10.5px;
  margin-bottom: 4px;
}
.rm-strategy {
  font-size: 9px;
  color: var(--text-3);
  padding-top: 5px;
  border-top: 1px dashed var(--border);
  margin-top: 5px;
  line-height: 1.5;
}
.rm-rewrite {
  font-size: 9.5px;
  color: var(--text-2);
  margin-top: 6px;
  line-height: 1.5;
}
.rm-rewrite span {
  margin-right: 4px;
}
.chunk-list {
  display: flex;
  flex-direction: column;
  gap: 9px;
}
/* 召回片段卡：点击打开受控预览 */
.chunk-card {
  border: 1px solid var(--border);
  border-radius: 10px;
  padding: 10px;
  cursor: pointer;
  transition: border-color 0.2s ease;
}
.chunk-card:hover {
  border-color: var(--brand-300);
}
.chunk-head {
  display: flex;
  align-items: flex-start;
  gap: 7px;
}
.chunk-doc {
  flex: 1;
  min-width: 0;
  display: flex;
  flex-direction: column;
}
.chunk-doc b {
  font-size: 10.5px;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}
.chunk-doc small {
  font-size: 9px;
  color: var(--text-3);
  margin-top: 1px;
}
.score-badge {
  font-size: 9.5px;
  font-weight: 650;
  color: var(--brand-600);
  background: var(--brand-50);
  padding: 2px 5px;
  border-radius: 5px;
}
.chunk-title {
  font-size: 9.5px;
  color: var(--text-2);
  font-weight: 550;
  margin: 7px 0 4px;
}
.chunk-text {
  font-size: 9.5px;
  color: var(--text-3);
  line-height: 1.6;
  display: -webkit-box;
  -webkit-line-clamp: 4;
  -webkit-box-orient: vertical;
  overflow: hidden;
}
.chunk-scores {
  display: flex;
  gap: 8px;
  margin-top: 7px;
  padding-top: 6px;
  border-top: 1px dashed var(--border);
  font-size: 8.5px;
  color: var(--text-3);
}
.insight-empty {
  padding: 46px 14px;
  text-align: center;
  color: var(--text-3);
  font-size: 11px;
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 8px;
}
.insight-empty .el-icon {
  font-size: 26px;
  opacity: 0.4;
}
.ctx-section {
  margin-bottom: 16px;
  padding-bottom: 14px;
  border-bottom: 1px dashed var(--border);
}
.ctx-section:last-child {
  border-bottom: none;
}
.ctx-title {
  display: flex;
  align-items: center;
  gap: 6px;
  font-size: 10.5px;
  font-weight: 600;
  color: var(--text-2);
  margin-bottom: 8px;
}
.memory-list {
  display: flex;
  flex-direction: column;
  gap: 7px;
}
.memory-item {
  padding: 9px 10px;
  border-radius: 9px;
  border: 1px solid var(--border);
  background: var(--bg-soft);
}
.memory-content {
  font-size: 9.5px;
  color: var(--text-2);
  line-height: 1.55;
  margin-top: 6px;
}
.ctx-empty {
  font-size: 9.5px;
  color: var(--text-3);
  line-height: 1.6;
  padding: 8px 0;
}
.kb-chips {
  display: flex;
  flex-wrap: wrap;
  gap: 5px;
}
.ctx-note {
  font-size: 9px;
  color: var(--text-3);
  margin-top: 8px;
  line-height: 1.5;
}
.guard-list {
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: 6px;
}
.guard-list span {
  display: flex;
  align-items: center;
  justify-content: space-between;
  font-size: 9.5px;
  color: var(--text-2);
  padding: 5px 7px;
  border-radius: 6px;
  background: var(--bg-soft);
}
.guard-list .dot {
  width: 5px;
  height: 5px;
}
.config-list {
  display: flex;
  flex-direction: column;
  gap: 5px;
}
.config-list div {
  display: flex;
  justify-content: space-between;
  font-size: 9.5px;
}
.config-list span {
  color: var(--text-3);
}
.preview-head {
  display: flex;
  align-items: center;
  gap: 11px;
  padding-bottom: 12px;
  border-bottom: 1px solid var(--border);
}
.preview-ic {
  width: 38px;
  height: 38px;
  border-radius: 10px;
  background: var(--brand-50);
  color: var(--brand-600);
  display: flex;
  align-items: center;
  justify-content: center;
  font-size: 18px;
}
.preview-title {
  flex: 1;
  min-width: 0;
}
.preview-title b {
  display: block;
  font-size: 14px;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}
.preview-title small {
  display: block;
  font-size: 10.5px;
  color: var(--text-3);
  margin-top: 3px;
}
.preview-bar {
  display: flex;
  align-items: center;
  gap: 10px;
  flex-wrap: wrap;
  padding: 10px 0;
}
.preview-pages {
  display: flex;
  flex-direction: column;
  gap: 12px;
}
.preview-page {
  position: relative;
  border: 1px solid var(--border);
  border-radius: 11px;
  padding: 12px 14px;
  background: var(--bg-soft);
  overflow: hidden;
}
.page-head {
  display: flex;
  align-items: center;
  gap: 8px;
  margin-bottom: 8px;
}
.page-no {
  font-family: var(--font-mono);
  font-size: 10px;
  font-weight: 700;
  color: var(--brand-600);
}
.page-title {
  flex: 1;
  font-size: 12px;
  font-weight: 600;
}
.page-content {
  font-size: 12px;
  line-height: 1.9;
  color: var(--text-2);
  white-space: pre-wrap;
}
.page-watermark {
  position: absolute;
  right: -10px;
  bottom: 6px;
  transform: rotate(-12deg);
  font-size: 9px;
  color: var(--text-3);
  opacity: 0.35;
  pointer-events: none;
}
.preview-foot {
  display: flex;
  align-items: center;
  gap: 7px;
  margin-top: 14px;
  padding: 9px 10px;
  border-radius: 8px;
  background: rgba(245, 158, 11, 0.07);
  color: #a16207;
  font-size: 10px;
  line-height: 1.5;
}
html.dark .preview-foot {
  color: #fcd34d;
}
/* 响应式：1400px 收起右栏、1240px 收窄会话栏、1000/820px 以下切换为单栏与抽屉式会话栏 */
@media (max-width: 1400px) {
  .insight-panel {
    width: 300px;
  }
}
@media (max-width: 1240px) {
  .insight-panel {
    display: none !important;
  }
}
@media (max-width: 1000px) {
  .conv-panel {
    width: 230px;
  }
  .agent-meta {
    display: none;
  }
}
@media (max-width: 820px) {
  .chat-page {
    padding: 10px;
  }
  .conv-panel {
    display: none;
  }
  .conv-panel.mobile-open {
    display: flex;
    position: fixed;
    inset: 68px auto 0 0;
    z-index: 45;
    width: 260px;
    border-radius: 0 14px 14px 0;
  }
  .mobile-conv-btn {
    display: flex;
    width: 30px;
    height: 30px;
    align-items: center;
    justify-content: center;
    border: 1px solid var(--border);
    border-radius: 8px;
    background: var(--bg-card);
    color: var(--text-2);
    cursor: pointer;
  }
  .message-area {
    padding: 18px 14px 8px;
  }
  .msg-main {
    max-width: 92%;
  }
  .suggest-grid {
    grid-template-columns: 1fr;
  }
  .chat-empty p {
    max-width: 90%;
  }
  .model-select {
    display: none;
  }
  .msg-actions {
    flex-wrap: wrap;
  }
}
</style>
