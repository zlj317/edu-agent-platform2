<!--
  LoginView.vue — 登录页
  页面用途：EduAgent 平台登录入口；左侧展示产品能力与平台指标，右侧为账号密码 / 统一身份认证登录面板。
  数据来源：无独立查询接口；登录时调用 session.login（Pinia session store）获取用户与权限，并写入会话状态。
  主要交互：账号密码登录（含回车提交）、演示账号一键登录、登录方式切换、SSO 提示、登录成功后按 redirect 参数跳转。
-->
<template>
  <!-- 整页两栏布局：左侧品牌宣传 hero，右侧登录面板 -->
  <div class="login-page">
    <!-- 左侧 Hero 区：动态光斑与网格背景，承载品牌与能力介绍 -->
    <section class="hero">
      <!-- 背景装饰层：三个高斯模糊光斑 + 网格纹理，不接收鼠标事件 -->
      <div class="mesh mesh-1" />
      <div class="mesh mesh-2" />
      <div class="mesh mesh-3" />
      <div class="grid-layer" />

      <!-- 顶部品牌栏：Logo、产品名与服务健康状态 -->
      <header class="hero-top">
        <div class="brand">
          <div class="brand-mark">EA<i /></div>
          <div>
            <b>EduAgent</b>
            <span>企业级教育 AI Agent 平台</span>
          </div>
        </div>
        <div class="status-chip"><span class="dot pulse" /> 所有服务运行正常</div>
      </header>

      <!-- Hero 主体：主标题、产品价值与能力矩阵 -->
      <div class="hero-body">
        <div class="eyebrow"><span /> Intelligent Education Infrastructure</div>
        <h1>让每一个学习问题<br /><em>都有据可依</em></h1>
        <p class="lead">
          统一接入多模型与 MCP 工具，以 RAG 引用溯源、三层记忆与 Prompt 灰度治理，
          为教学、实训与教务场景提供可信、可控、可观测的 Agent 能力。
        </p>

        <!-- 能力矩阵：引用溯源 / 工具编排 / 过程可观测 / 安全管控 四项卖点 -->
        <div class="feature-grid">
          <div class="feature">
            <div class="f-icon"><el-icon><Collection /></el-icon></div>
            <div>
              <b>引用可溯源</b>
              <span>混合检索 + 重排，答案逐条对齐教材页码</span>
            </div>
          </div>
          <div class="feature">
            <div class="f-icon violet"><el-icon><Connection /></el-icon></div>
            <div>
              <b>工具可编排</b>
              <span>MCP 零代码接入存量教务与仿真系统</span>
            </div>
          </div>
          <div class="feature">
            <div class="f-icon cyan"><el-icon><DataLine /></el-icon></div>
            <div>
              <b>过程可观测</b>
              <span>步骤级轨迹、用量归因与审计留痕</span>
            </div>
          </div>
          <div class="feature">
            <div class="f-icon amber"><el-icon><Lock /></el-icon></div>
            <div>
              <b>安全可管控</b>
              <span>提示注入拦截、PII 脱敏与 HITL 审批</span>
            </div>
          </div>
        </div>

        <!-- 平台核心指标：租户数、可用性、首字时延、引用覆盖率（静态展示数据） -->
        <div class="stats-row">
          <div class="stat">
            <b>50+</b>
            <span>高校与职教租户</span>
          </div>
          <div class="stat">
            <b>99.97%</b>
            <span>平台可用性</span>
          </div>
          <div class="stat">
            <b>1.18s</b>
            <span>首字时延 P95</span>
          </div>
          <div class="stat">
            <b>93.2%</b>
            <span>引用覆盖率</span>
          </div>
        </div>

        <!-- 悬浮示例卡：展示一次带引用溯源的问答样例，持续上下浮动 -->
        <div class="floating-card">
          <div class="fc-head">
            <span class="pill brand"><span class="dot" /> 教学助理 · 实时</span>
            <span class="tiny dim mono">trace 7f2a…c91</span>
          </div>
          <div class="fc-q">伺服电机复位失败，驱动器显示 AL.32，我该怎么排查？</div>
          <div class="fc-a">
            <span class="fc-badge">结论</span>
            AL.32 表示过载保护动作，应先检查机械卡滞与负载，等待散热 5 分钟后复位。
            <span class="cite-demo">[1]</span>
          </div>
          <div class="fc-foot">
            <span><span class="dot" /> 引用 3 条</span>
            <span>首字 860ms</span>
            <span>Qwen2.5-72B</span>
            <span class="fc-live">实时生成</span>
          </div>
        </div>
      </div>

      <!-- 底部合规与信创适配标识 -->
      <footer class="hero-foot">
        <span>等保三级</span><i />
        <span>ISO 27001</span><i />
        <span>国产化适配 · 达梦 DM8</span><i />
        <span>Java 21 · Spring Boot 4.2</span>
      </footer>
    </section>

    <!-- 右侧登录面板：登录方式切换、表单、演示账号与法律声明 -->
    <section class="panel">
      <div class="panel-inner">
        <!-- 面板顶部：移动端品牌标识 + 开通账号入口 -->
        <div class="panel-top">
          <div class="mobile-brand">
            <div class="brand-mark sm">EA</div>
            <b>EduAgent</b>
          </div>
          <span class="tiny dim">还没有账号？<a class="link">联系管理员开通</a></span>
        </div>

        <!-- 登录表单主体：标题、副标题、登录方式 Tab 与对应表单 -->
        <div class="form-wrap">
          <h2>欢迎回来</h2>
          <p class="form-sub">登录 EduAgent 控制台，继续你的教学与治理工作。</p>

          <!-- 登录方式切换：账号密码 / 统一身份认证，激活态由 mode 驱动 -->
          <div class="login-tabs">
            <button :class="{ active: mode === 'account' }" @click="mode = 'account'">账号登录</button>
            <button :class="{ active: mode === 'sso' }" @click="mode = 'sso'">统一身份认证</button>
          </div>

          <!-- 账号登录：受控输入 + 前端非空校验，回车与按钮均触发 submit -->
          <template v-if="mode === 'account'">
            <el-form @submit.prevent="submit">
              <label class="field-label">账号</label>
              <el-input v-model="username" size="large" placeholder="请输入账号" :prefix-icon="User" />
              <label class="field-label">密码</label>
              <el-input
                v-model="password"
                size="large"
                type="password"
                show-password
                placeholder="请输入密码"
                :prefix-icon="Lock"
                @keyup.enter="submit"
              />
              <div class="form-help">
                <el-checkbox v-model="remember">记住我</el-checkbox>
                <a class="link">忘记密码？</a>
              </div>
              <el-button class="submit-btn" type="primary" size="large" :loading="loading" @click="submit">
                进入控制台
                <el-icon class="ml-6"><Right /></el-icon>
              </el-button>
            </el-form>
          </template>

          <!-- 统一身份认证：演示环境仅提示，不发起真实 CAS/OAuth2 跳转 -->
          <template v-else>
            <div class="sso-box">
              <div class="sso-logo"><el-icon><OfficeBuilding /></el-icon></div>
              <b>华东师范大学 · 统一身份认证</b>
              <p>跳转学校 CAS / OAuth2 完成认证，自动同步组织与角色。</p>
              <el-button type="primary" plain size="large" class="sso-btn" @click="ssoLogin">
                前往统一认证
              </el-button>
            </div>
          </template>

          <!-- 演示账号区：遍历 demoAccounts 渲染角色卡片，点击即用默认密码登录 -->
          <div class="demo-section">
            <div class="demo-title"><span>演示账号 · 点击直接登录</span><i /></div>
            <div class="demo-grid">
              <button v-for="acc in demoAccounts" :key="acc.username" class="demo-card" @click="quickLogin(acc)">
                <span class="demo-avatar" :style="{ background: acc.color }">{{ acc.initial }}</span>
                <span class="demo-meta">
                  <b>{{ acc.name }}</b>
                  <small>{{ acc.role }}</small>
                </span>
                <el-icon class="demo-arrow"><ArrowRight /></el-icon>
              </button>
            </div>
          </div>

          <!-- 法律与审计提示 -->
          <div class="legal">
            登录即表示同意 <a class="link">服务条款</a> 与 <a class="link">隐私政策</a>。
            <span class="legal-dot" /> 本系统已开启全量审计
          </div>
        </div>

        <!-- 面板底部：版权与版本信息 -->
        <div class="panel-foot">
          <span>© 2026 EduAgent Platform</span>
          <span>v1.0.0 · 生产环境</span>
        </div>
      </div>
    </section>
  </div>
</template>

<script setup lang="ts">
import { ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { User, Lock } from '@element-plus/icons-vue'
import { useSessionStore } from '@/stores/session'

// 路由与全局会话：router/route 负责登录后跳转与读取 redirect 参数，session 保存登录态
const router = useRouter()
const route = useRoute()
const session = useSessionStore()

// 登录方式：'account' 账号密码，'sso' 统一身份认证
const mode = ref('account')
// 表单账号，默认填充演示运营账号，便于快速体验
const username = ref('operator')
// 表单密码，默认填充演示密码
const password = ref('123456')
// 是否记住我（仅前端状态，未做持久化）
const remember = ref(true)
// 登录请求进行中标记，用于按钮 loading 与防重复提交
const loading = ref(false)

// 演示账号清单：username 用于登录，name/role/initial/color 用于卡片展示
const demoAccounts = [
  { username: 'student', name: '林晓', role: '学生 · 机电 2301', initial: 'LX', color: 'linear-gradient(135deg,#12a085,#0b6152)' },
  { username: 'teacher', name: '陈立', role: '教师 · 实训教研组', initial: 'CL', color: 'linear-gradient(135deg,#6d5ef8,#4c3fd8)' },
  { username: 'operator', name: '周敏', role: '平台运营 · AI 平台组', initial: 'ZM', color: 'linear-gradient(135deg,#0891b2,#0e7490)' },
  { username: 'admin', name: '沈舟', role: '超级管理员 · 信息化办', initial: 'SZ', color: 'linear-gradient(135deg,#f59e0b,#b45309)' }
]

/**
 * 提交登录
 * 入参：无（读取 username / password 两个 ref）
 * 返回：Promise<void>
 * 状态变化：loading 置 true 期间禁用按钮；成功后写入 session 并跳转 redirect 或 /dashboard，
 *          失败时错误提示由请求层统一处理，finally 恢复 loading。
 */
async function submit() {
  if (!username.value || !password.value) {
    ElMessage.warning('请输入账号与密码')
    return
  }
  loading.value = true
  try {
    await session.login(username.value, password.value)
    const redirect = (route.query.redirect as string) || '/dashboard'
    router.push(redirect)
  } catch (error: any) {
    // 错误消息已由请求层提示
  } finally {
    loading.value = false
  }
}

/**
 * 演示账号一键登录
 * 入参：acc —— demoAccounts 中的一项
 * 返回：Promise<void>（内部复用 submit）
 * 状态变化：先覆盖 username/password 表单值，再直接提交登录
 */
async function quickLogin(acc: (typeof demoAccounts)[number]) {
  username.value = acc.username
  password.value = '123456'
  await submit()
}

/** SSO 登录：演示环境未接入统一认证，仅给出提示文案 */
function ssoLogin() {
  ElMessage.info('演示环境未接入统一认证，请使用右侧演示账号登录')
}
</script>

<style scoped>
/* 登录页整体样式：左侧深色氛围宣传区 + 右侧浅色表单面板 */
/* 整页栅格：左侧宣传区自适应，右侧登录面板最小 430px */
.login-page {
  min-height: 100vh;
  display: grid;
  grid-template-columns: minmax(0, 1.18fr) minmax(430px, 0.82fr);
  background: #08121f;
}
/* Hero 容器：深色径向渐变背景，纵向陈列品牌内容 */
.hero {
  position: relative;
  overflow: hidden;
  padding: 34px 52px 26px;
  display: flex;
  flex-direction: column;
  background: radial-gradient(1200px 700px at 20% 0%, #0f2436 0%, #08121f 58%, #070f19 100%);
  color: #e2e8f0;
}
/* 氛围光斑：高斯模糊圆 + drift 位移/缩放动画，营造流动光感 */
.mesh {
  position: absolute;
  border-radius: 50%;
  filter: blur(80px);
  opacity: 0.55;
  pointer-events: none;
}
.mesh-1 {
  width: 520px;
  height: 520px;
  top: -160px;
  left: -120px;
  background: radial-gradient(circle, rgba(18, 160, 133, 0.5), transparent 65%);
  animation: drift 16s ease-in-out infinite alternate;
}
.mesh-2 {
  width: 420px;
  height: 420px;
  top: 26%;
  right: -140px;
  background: radial-gradient(circle, rgba(109, 94, 248, 0.42), transparent 65%);
  animation: drift 20s ease-in-out infinite alternate-reverse;
}
.mesh-3 {
  width: 360px;
  height: 360px;
  bottom: -140px;
  left: 28%;
  background: radial-gradient(circle, rgba(8, 145, 178, 0.34), transparent 65%);
  animation: drift 18s ease-in-out infinite alternate;
}
.grid-layer {
  position: absolute;
  inset: 0;
  background-image: linear-gradient(rgba(148, 163, 184, 0.055) 1px, transparent 1px),
    linear-gradient(90deg, rgba(148, 163, 184, 0.055) 1px, transparent 1px);
  background-size: 54px 54px;
  mask-image: radial-gradient(ellipse at 30% 20%, #000 0%, transparent 72%);
  pointer-events: none;
}
.hero-top {
  position: relative;
  z-index: 2;
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 16px;
}
.brand {
  display: flex;
  align-items: center;
  gap: 12px;
}
.brand-mark {
  width: 42px;
  height: 42px;
  border-radius: 12px;
  background: linear-gradient(135deg, #12a085, #0b6152 58%, #6d5ef8);
  display: flex;
  align-items: center;
  justify-content: center;
  font-weight: 800;
  font-size: 15px;
  color: #fff;
  position: relative;
  box-shadow: 0 10px 30px rgba(18, 160, 133, 0.35);
}
.brand-mark i {
  position: absolute;
  inset: 2px;
  border: 1px solid rgba(255, 255, 255, 0.2);
  border-radius: 9px;
}
.brand-mark.sm {
  width: 32px;
  height: 32px;
  border-radius: 9px;
  font-size: 12px;
}
.brand b {
  display: block;
  font-size: 17px;
  letter-spacing: -0.02em;
}
.brand span {
  display: block;
  font-size: 10px;
  letter-spacing: 0.12em;
  color: #64748b;
  margin-top: 3px;
  text-transform: uppercase;
}
.status-chip {
  display: flex;
  align-items: center;
  gap: 8px;
  padding: 7px 12px;
  border-radius: 999px;
  border: 1px solid rgba(94, 234, 212, 0.18);
  background: rgba(18, 160, 133, 0.08);
  color: #99f6e4;
  font-size: 11.5px;
  white-space: nowrap;
}
.hero-body {
  position: relative;
  z-index: 2;
  flex: 1;
  display: flex;
  flex-direction: column;
  justify-content: center;
  max-width: 680px;
  padding: 28px 0 20px;
}
.eyebrow {
  display: flex;
  align-items: center;
  gap: 10px;
  font-size: 11px;
  letter-spacing: 0.2em;
  text-transform: uppercase;
  color: #2dd4bf;
  font-weight: 650;
  margin-bottom: 18px;
}
.eyebrow span {
  width: 26px;
  height: 2px;
  background: linear-gradient(90deg, #2dd4bf, transparent);
}
h1 {
  margin: 0;
  font-size: clamp(38px, 4.2vw, 58px);
  line-height: 1.1;
  letter-spacing: -0.04em;
  font-weight: 750;
  color: #f8fafc;
}
h1 em {
  font-style: normal;
  background: linear-gradient(100deg, #5eead4 0%, #38bdf8 48%, #a78bfa 100%);
  -webkit-background-clip: text;
  background-clip: text;
  -webkit-text-fill-color: transparent;
}
.lead {
  margin: 22px 0 0;
  font-size: 14.5px;
  line-height: 1.95;
  color: #94a3b8;
  max-width: 580px;
}
.feature-grid {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 14px;
  margin-top: 30px;
}
.feature {
  display: flex;
  gap: 12px;
  padding: 13px 14px;
  border-radius: 13px;
  background: rgba(148, 163, 184, 0.055);
  border: 1px solid rgba(148, 163, 184, 0.1);
  backdrop-filter: blur(8px);
  transition: border-color 0.25s ease, transform 0.25s ease, background 0.25s ease;
}
.feature:hover {
  border-color: rgba(45, 212, 191, 0.28);
  background: rgba(18, 160, 133, 0.07);
  transform: translateY(-2px);
}
.f-icon {
  width: 34px;
  height: 34px;
  border-radius: 9px;
  flex: none;
  display: flex;
  align-items: center;
  justify-content: center;
  background: rgba(18, 160, 133, 0.16);
  color: #5eead4;
  font-size: 16px;
}
.f-icon.violet {
  background: rgba(109, 94, 248, 0.16);
  color: #c4bcff;
}
.f-icon.cyan {
  background: rgba(8, 145, 178, 0.18);
  color: #67e8f9;
}
.f-icon.amber {
  background: rgba(245, 158, 11, 0.15);
  color: #fcd34d;
}
.feature b {
  display: block;
  font-size: 12.5px;
  color: #e2e8f0;
  font-weight: 600;
}
.feature span {
  display: block;
  margin-top: 3px;
  font-size: 11.5px;
  color: #7c8ca3;
  line-height: 1.55;
}
.stats-row {
  display: flex;
  gap: 34px;
  margin-top: 30px;
  padding-top: 20px;
  border-top: 1px solid rgba(148, 163, 184, 0.1);
}
.stat b {
  display: block;
  font-size: 22px;
  font-weight: 700;
  letter-spacing: -0.02em;
  color: #f1f5f9;
}
.stat span {
  display: block;
  font-size: 11px;
  color: #64748b;
  margin-top: 4px;
}
/* 悬浮示例卡：玻璃拟态卡片，float 动画使其轻微上下漂浮 */
.floating-card {
  position: absolute;
  right: -18px;
  bottom: 22px;
  width: 430px;
  padding: 16px 18px;
  border-radius: 16px;
  background: rgba(13, 26, 42, 0.74);
  border: 1px solid rgba(94, 234, 212, 0.16);
  backdrop-filter: blur(18px);
  box-shadow: 0 30px 70px rgba(2, 8, 20, 0.55);
  animation: float 6s ease-in-out infinite;
}
.fc-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 10px;
}
.fc-q {
  margin-top: 12px;
  padding: 10px 12px;
  border-radius: 10px;
  background: rgba(148, 163, 184, 0.08);
  font-size: 12px;
  color: #cbd5e1;
  border: 1px solid rgba(148, 163, 184, 0.08);
}
.fc-a {
  margin-top: 10px;
  font-size: 12px;
  line-height: 1.75;
  color: #94a3b8;
}
.fc-badge {
  display: inline-block;
  margin-right: 6px;
  padding: 1px 6px;
  border-radius: 5px;
  background: rgba(94, 234, 212, 0.12);
  color: #5eead4;
  font-size: 10.5px;
  font-weight: 600;
}
.cite-demo {
  color: #5eead4;
  font-size: 10.5px;
  font-weight: 600;
}
.fc-foot {
  display: flex;
  align-items: center;
  gap: 14px;
  margin-top: 13px;
  padding-top: 11px;
  border-top: 1px solid rgba(148, 163, 184, 0.1);
  font-size: 10.5px;
  color: #64748b;
}
.fc-foot span {
  display: flex;
  align-items: center;
  gap: 5px;
}
.fc-live {
  margin-left: auto;
  color: #5eead4;
}
.hero-foot {
  position: relative;
  z-index: 2;
  display: flex;
  align-items: center;
  gap: 12px;
  font-size: 10.5px;
  color: #4b5c72;
  letter-spacing: 0.02em;
}
.hero-foot i {
  width: 3px;
  height: 3px;
  border-radius: 50%;
  background: #334155;
}
/* 右侧面板：浅色底，居中承载登录表单，右上角有柔光装饰 */
.panel {
  position: relative;
  background: var(--bg-body);
  display: flex;
  align-items: center;
  justify-content: center;
  padding: 32px;
  overflow: hidden;
}
.panel::before {
  content: '';
  position: absolute;
  top: -100px;
  right: -100px;
  width: 320px;
  height: 320px;
  border-radius: 50%;
  background: radial-gradient(circle, rgba(18, 160, 133, 0.12), transparent 68%);
}
.panel-inner {
  position: relative;
  width: 100%;
  max-width: 396px;
  display: flex;
  flex-direction: column;
  min-height: 640px;
}
.panel-top {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
}
.mobile-brand {
  display: flex;
  align-items: center;
  gap: 9px;
  font-size: 15px;
}
.form-wrap {
  flex: 1;
  display: flex;
  flex-direction: column;
  justify-content: center;
  padding: 26px 0 18px;
}
h2 {
  margin: 0;
  font-size: 28px;
  font-weight: 720;
  letter-spacing: -0.03em;
  color: var(--text-1);
}
.form-sub {
  margin: 9px 0 22px;
  font-size: 13px;
  color: var(--text-2);
  line-height: 1.7;
}
.login-tabs {
  display: flex;
  gap: 6px;
  padding: 4px;
  border-radius: 11px;
  background: var(--bg-soft);
  border: 1px solid var(--border);
  margin-bottom: 20px;
}
.login-tabs button {
  flex: 1;
  height: 34px;
  border: none;
  border-radius: 8px;
  background: transparent;
  font-size: 12.5px;
  font-weight: 550;
  color: var(--text-2);
  cursor: pointer;
  transition: all 0.2s ease;
  font-family: var(--font-sans);
}
.login-tabs button.active {
  background: var(--bg-card);
  color: var(--text-1);
  box-shadow: var(--shadow-sm);
}
.field-label {
  display: block;
  font-size: 12px;
  font-weight: 600;
  color: var(--text-2);
  margin: 14px 0 7px;
}
.field-label:first-of-type {
  margin-top: 0;
}
.form-help {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin: 14px 0 18px;
  font-size: 12px;
}
.link {
  color: var(--brand-600);
  cursor: pointer;
  font-weight: 550;
}
.submit-btn {
  width: 100%;
  height: 44px;
  border-radius: 11px;
  font-size: 14px;
  font-weight: 600;
  letter-spacing: 0.01em;
  background: linear-gradient(100deg, #0e7c66, #12a085 55%, #0f9f86);
  border: none;
}
.ml-6 {
  margin-left: 6px;
}
.sso-box {
  padding: 22px 18px;
  border-radius: 14px;
  border: 1px dashed var(--border-strong);
  background: var(--bg-soft);
  text-align: center;
  margin-bottom: 18px;
}
.sso-logo {
  width: 44px;
  height: 44px;
  margin: 0 auto 10px;
  border-radius: 12px;
  background: var(--violet-100);
  color: #5b4be0;
  display: flex;
  align-items: center;
  justify-content: center;
  font-size: 20px;
}
.sso-box b {
  font-size: 13px;
}
.sso-box p {
  margin: 7px 0 14px;
  font-size: 11.5px;
  color: var(--text-3);
  line-height: 1.6;
}
.sso-btn {
  width: 100%;
}
.demo-section {
  margin-top: 20px;
  padding-top: 18px;
  border-top: 1px dashed var(--border);
}
.demo-title {
  display: flex;
  align-items: center;
  gap: 12px;
  font-size: 11px;
  color: var(--text-3);
  letter-spacing: 0.04em;
  margin-bottom: 12px;
}
.demo-title i {
  flex: 1;
  height: 1px;
  background: var(--border);
}
.demo-grid {
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: 8px;
}
.demo-card {
  display: flex;
  align-items: center;
  gap: 9px;
  padding: 9px 10px;
  border-radius: 10px;
  border: 1px solid var(--border);
  background: var(--bg-card);
  cursor: pointer;
  text-align: left;
  transition: all 0.2s ease;
  font-family: var(--font-sans);
}
.demo-card:hover {
  border-color: var(--brand-300);
  box-shadow: 0 6px 18px rgba(18, 160, 133, 0.1);
  transform: translateY(-1px);
}
.demo-avatar {
  width: 28px;
  height: 28px;
  border-radius: 8px;
  flex: none;
  display: flex;
  align-items: center;
  justify-content: center;
  color: #fff;
  font-size: 10px;
  font-weight: 700;
}
.demo-meta {
  display: flex;
  flex-direction: column;
  min-width: 0;
}
.demo-meta b {
  font-size: 11.5px;
  color: var(--text-1);
  font-weight: 600;
}
.demo-meta small {
  font-size: 9.5px;
  color: var(--text-3);
  margin-top: 1px;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}
.demo-arrow {
  margin-left: auto;
  color: var(--text-3);
  font-size: 12px;
}
.legal {
  margin-top: 16px;
  font-size: 10.5px;
  color: var(--text-3);
  line-height: 1.7;
}
.legal-dot {
  display: inline-block;
  width: 4px;
  height: 4px;
  border-radius: 50%;
  background: var(--brand-400);
  margin: 0 6px 2px;
}
.panel-foot {
  display: flex;
  align-items: center;
  justify-content: space-between;
  font-size: 10.5px;
  color: var(--text-3);
  padding-top: 12px;
  border-top: 1px solid var(--border);
}

/* 光斑漂移动画：向右下平移并轻微放大，形成持续呼吸感 */
@keyframes drift {
  from {
    transform: translate3d(0, 0, 0) scale(1);
  }
  to {
    transform: translate3d(40px, 30px, 0) scale(1.12);
  }
}
/* 悬浮卡上下浮动动画 */
@keyframes float {
  0%,
  100% {
    transform: translateY(0);
  }
  50% {
    transform: translateY(-10px);
  }
}

/* 响应式：1180px 以下隐藏悬浮卡并收窄栅格；980px 以下隐藏 Hero 只保留表单 */
@media (max-width: 1180px) {
  .floating-card {
    display: none;
  }
  .login-page {
    grid-template-columns: minmax(0, 1fr) minmax(400px, 0.9fr);
  }
  .hero {
    padding: 30px 38px 22px;
  }
}
@media (max-width: 980px) {
  .login-page {
    grid-template-columns: 1fr;
    background: var(--bg-body);
  }
  .hero {
    display: none;
  }
  .panel {
    min-height: 100vh;
    padding: 26px 22px;
  }
  .mobile-brand {
    display: flex !important;
  }
  .panel-inner {
    min-height: auto;
  }
  .form-wrap {
    justify-content: flex-start;
    padding-top: 44px;
  }
}
@media (min-width: 981px) {
  .mobile-brand {
    display: none !important;
  }
}
</style>
