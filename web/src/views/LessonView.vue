<!--
  LessonView.vue — 智能备课页
  页面用途：选择课程/课题/班级/课时/模板与关注重点，调用 Agent 一键生成完整教案
           （教学目标、重难点、教学环节、分层任务、资源、板书、作业与备课建议）。
  数据来源：GET lessonApi.workspace()（课程、模板、最近备课与统计）；POST lessonApi.generate()（生成教案）。
  主要交互：切换课程联动课题、选择模板、生成教案、点击最近备课复用参数、刷新备课空间。
-->
<template>
  <!-- 页面根容器：备课工作台布局 -->
  <div class="page page-wide lesson">
    <!-- 页面头部：本周备课/采用率指标与刷新、AI 生成操作 -->
    <PageHeader
      eyebrow="TEACHING STUDIO"
      title="智能备课"
      subtitle="结合课程知识点与班级学情，一键生成含教学目标、分层任务与资源清单的完整教案。"
    >
      <template #actions>
        <span class="stat-chip"><b>{{ ws.stats?.weekPlans || '-' }}</b> 本周备课</span>
        <span class="stat-chip"><b>{{ ws.stats?.adoptionRate || '-' }}%</b> 采用率</span>
        <el-button plain :loading="loading" @click="load">
          <el-icon><Refresh /></el-icon> 刷新
        </el-button>
        <el-button type="primary" :loading="generating" @click="generate">
          <el-icon><MagicStick /></el-icon> AI 生成教案
        </el-button>
      </template>
    </PageHeader>

    <!-- 左右分栏：左侧备课参数表单，右侧教案预览 -->
    <div class="studio-grid">
      <!-- 左侧参数卡：课程/课题/班级/课时/模板/关注重点 + 最近备课 -->
      <div class="card config-card">
        <div class="card-head">
          <div>
            <div class="card-title">备课参数</div>
            <div class="card-sub">选择课程、模板与关注重点</div>
          </div>
          <span class="pill brand"><i class="dot pulse" /> Agent 就绪</span>
        </div>

        <div class="field">
          <label>课程</label>
          <el-select v-model="form.course" size="default" @change="onCourseChange">
            <el-option v-for="c in ws.courses" :key="c.id" :label="c.name" :value="c.id">
              <span>{{ c.name }}</span>
              <span class="opt-meta">{{ c.classes }}</span>
            </el-option>
          </el-select>
        </div>

        <div class="field">
          <label>课题</label>
          <el-input v-model="form.topic" placeholder="如：G02/G03 圆弧插补指令应用" />
        </div>

        <div class="field-row">
          <div class="field">
            <label>授课班级</label>
            <el-input v-model="form.className" />
          </div>
          <div class="field">
            <label>课时</label>
            <el-select v-model="form.minutes">
              <el-option :value="45" label="45 分钟" />
              <el-option :value="90" label="90 分钟" />
              <el-option :value="135" label="135 分钟" />
            </el-select>
          </div>
        </div>

        <!-- 模板选择：tone 类决定配色，active 类标记当前选中模板 -->
        <div class="field">
          <label>教学模板</label>
          <div class="tmpl-list">
            <button
              v-for="t in ws.templates"
              :key="t.id"
              class="tmpl-item"
              :class="[`tone-${t.tone}`, { active: form.template === t.id }]"
              @click="form.template = t.id"
            >
              <b>{{ t.name }}</b>
              <span>{{ t.desc }}</span>
            </button>
          </div>
        </div>

        <div class="field">
          <label>关注重点</label>
          <el-input v-model="form.focus" placeholder="如：参数匹配、安全规范、操作顺序" />
        </div>

        <el-button class="gen-btn" type="primary" :loading="generating" @click="generate">
          <el-icon><MagicStick /></el-icon> 生成教案
        </el-button>

        <!-- 最近备课：点击某条记录会回填参数并重新生成 -->
        <div class="recent">
          <div class="recent-title">最近备课</div>
          <button v-for="r in ws.recent" :key="r.title" class="recent-row" @click="useRecent(r)">
            <div>
              <b>{{ r.title }}</b>
              <span>{{ r.template }} · {{ r.class }} · {{ r.time }}</span>
            </div>
            <span class="pill" :class="r.status === '已采用' ? 'brand' : 'amber'">{{ r.status }}</span>
          </button>
        </div>
      </div>

      <!-- 右侧教案预览卡：generating 时整卡显示加载遮罩，plan 为空时显示引导空态 -->
      <div v-loading="generating" element-loading-text="Agent 正在生成教案…" class="card plan-card">
        <template v-if="plan">
          <!-- 教案头部：标题、班级/课时/关注点元信息与数量徽标 -->
          <div class="plan-head">
            <div>
              <div class="plan-eyebrow"><span class="dot pulse" /> AI 教案 · {{ plan.template }}</div>
              <h2>{{ plan.title }}</h2>
              <div class="plan-meta">
                <span>{{ plan.className }}</span>
                <span>{{ plan.minutes }} 分钟</span>
                <span>关注：{{ plan.focus }}</span>
                <span class="mono dim">{{ plan.generatedAt }}</span>
              </div>
            </div>
            <div class="plan-badges">
              <span class="pill brand">{{ plan.phases?.length }} 个环节</span>
              <span class="pill violet">{{ plan.layers?.length }} 层任务</span>
              <span class="pill cyan">{{ plan.resources?.length }} 项资源</span>
            </div>
          </div>

          <!-- 01 教学目标：编号列表 -->
          <div class="block">
            <div class="block-title"><span class="block-idx">01</span> 教学目标</div>
            <div class="obj-list">
              <div v-for="(o, i) in plan.objectives" :key="i" class="obj-item">
                <span class="obj-no">{{ i + 1 }}</span>
                <p>{{ o }}</p>
              </div>
            </div>
          </div>

          <!-- 教学重点 / 难点：左右双栏对照，hard 类使用橙色警示配色 -->
          <div class="kd-grid">
            <div class="kd-box">
              <div class="kd-title"><el-icon><Aim /></el-icon> 教学重点</div>
              <ul><li v-for="k in plan.keyPoints" :key="k">{{ k }}</li></ul>
            </div>
            <div class="kd-box hard">
              <div class="kd-title"><el-icon><Warning /></el-icon> 教学难点</div>
              <ul><li v-for="d in plan.difficulties" :key="d">{{ d }}</li></ul>
            </div>
          </div>

          <!-- 02 教学环节：按环节顺序展示，每项按索引错峰执行 phase-in 动画 -->
          <div class="block">
            <div class="block-title"><span class="block-idx">02</span> 教学环节</div>
            <div class="phase-line">
              <div v-for="(p, i) in plan.phases" :key="p.name" class="phase-item" :style="{ animationDelay: `${i * 70}ms` }">
                <div class="phase-no">{{ i + 1 }}</div>
                <div class="phase-body">
                  <div class="phase-top">
                    <b>{{ p.name }}</b>
                    <span class="pill">{{ p.minutes }} 分钟</span>
                    <span class="agent-tag"><el-icon><Cpu /></el-icon>{{ p.agent }}</span>
                  </div>
                  <ul>
                    <li v-for="a in p.activities" :key="a">{{ a }}</li>
                  </ul>
                </div>
              </div>
            </div>
          </div>

          <!-- 03 分层任务：基础/进阶/挑战三档，顶部边框色由 lv-级别 类区分 -->
          <div class="block">
            <div class="block-title"><span class="block-idx">03</span> 分层任务</div>
            <div class="layer-grid">
              <div v-for="l in plan.layers" :key="l.level" class="layer-card" :class="`lv-${l.level}`">
                <div class="layer-head">
                  <span class="layer-tag">{{ l.level }}</span>
                  <b>{{ l.title }}</b>
                </div>
                <p>{{ l.detail }}</p>
                <div class="layer-res">
                  <span v-for="r in l.resources" :key="r">{{ r }}</span>
                </div>
              </div>
            </div>
          </div>

          <!-- 04/05 双栏：资源推荐 + 板书设计 -->
          <div class="two-col">
            <div class="soft-block">
              <div class="block-title"><span class="block-idx">04</span> 资源推荐</div>
              <div class="res-list">
                <div v-for="r in plan.resources" :key="r.title" class="res-row">
                  <span class="res-type">{{ r.type }}</span>
                  <div>
                    <b>{{ r.title }}</b>
                    <span>{{ r.meta }}</span>
                  </div>
                </div>
              </div>
            </div>
            <div class="soft-block">
              <div class="block-title"><span class="block-idx">05</span> 板书设计</div>
              <div class="board-list">
                <div v-for="b in plan.board" :key="b.title" class="board-item">
                  <b>{{ b.title }}</b>
                  <ul><li v-for="it in b.items" :key="it">{{ it }}</li></ul>
                </div>
              </div>
            </div>
          </div>

          <!-- 06 课后作业：编号列表 -->
          <div class="soft-block">
            <div class="block-title"><span class="block-idx">06</span> 课后作业</div>
            <div class="hw-list">
              <div v-for="(h, i) in plan.homework" :key="i" class="hw-item">
                <span class="hw-no">{{ i + 1 }}</span>{{ h }}
              </div>
            </div>
          </div>

          <!-- Agent 备课建议：紫色虚线框与普通内容区分 -->
          <div class="ai-box">
            <div class="ai-head"><el-icon><MagicStick /></el-icon> Agent 备课建议</div>
            <ul><li v-for="n in plan.aiNotes" :key="n">{{ n }}</li></ul>
          </div>
        </template>
        <!-- 空态：尚未生成教案时的引导说明 -->
        <div v-else class="plan-empty">
          <el-icon><Memo /></el-icon>
          <h3>填写参数后生成教案</h3>
          <p>Agent 将结合课程知识点与班级学情，输出可直接使用的教学方案。</p>
        </div>
      </div>
    </div>
  </div>
</template>

<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import { ElMessage } from 'element-plus'
import PageHeader from '@/components/PageHeader.vue'
import { lessonApi } from '@/api'

// 备课工作区数据：courses/templates/recent/stats，初始给空结构
const ws = ref<any>({ courses: [], templates: [], recent: [], stats: {} })
// 当前生成的教案（null 时展示空态引导）
const plan = ref<any>(null)
// 工作区数据加载中标记（刷新按钮 loading）
const loading = ref(false)
// 教案生成中标记（按钮 loading 与预览卡遮罩）
const generating = ref(false)

// 备课参数表单：与后端 generate 接口字段一一对应
const form = reactive({
  // 课程 ID
  course: 'nc',
  // 课题
  topic: 'G02/G03 圆弧插补指令应用',
  // 授课班级
  className: '数控 2302',
  // 课时（分钟）
  minutes: 90,
  // 教学模板 ID
  template: 'integrated',
  // 关注重点
  focus: '参数匹配与安全规范'
})

// 课程 → 默认课题映射：切换课程时用于自动填充课题
const courseTopics: Record<string, string> = {
  nc: 'G02/G03 圆弧插补指令应用',
  plc: '电机正反转联锁控制',
  robot: '工具坐标系标定',
  child: '故事教学活动的提问设计'
}

/**
 * 课程切换回调
 * 入参：value —— 新课程 ID
 * 副作用：按映射表改写 form.topic，未命中时保留原课题
 */
function onCourseChange(value: string) {
  form.topic = courseTopics[value] || form.topic
}

/**
 * 加载备课工作区
 * 返回：Promise<void>
 * 状态变化：loading 控制刷新按钮；成功写入 ws，失败弹出错误，finally 复位
 */
async function load() {
  loading.value = true
  try {
    ws.value = await lessonApi.workspace()
  } catch (e: any) {
    ElMessage.error(e?.message || '备课数据加载失败')
  } finally {
    loading.value = false
  }
}

/**
 * 生成教案
 * 前置校验：课题不能为空
 * 返回：Promise<void>
 * 状态变化：generating 控制按钮与预览遮罩；成功后写入 plan 并提示，失败提示错误
 */
async function generate() {
  if (!form.topic.trim()) {
    ElMessage.warning('请先填写课题')
    return
  }
  generating.value = true
  try {
    plan.value = await lessonApi.generate({ ...form })
    ElMessage.success('教案已生成')
  } catch (e: any) {
    ElMessage.error(e?.message || '教案生成失败')
  } finally {
    generating.value = false
  }
}

/**
 * 复用最近备课记录
 * 入参：r —— 最近备课项（title/class/template 等）
 * 逻辑：从 "课程 · 课题" 形式标题中取最后一段作为课题，回填班级后立即重新生成
 */
function useRecent(r: any) {
  form.topic = String(r.title).split(' · ').slice(-1)[0] || form.topic
  form.className = r.class
  generate()
}

// 挂载：先加载工作区数据，再自动按默认参数生成一份教案
onMounted(async () => {
  await load()
  await generate()
})
</script>

<style scoped>
/* 备课页样式：左侧固定参数栏 + 右侧教案长文档 */
/* 页面整体入场：淡入并轻微上移 */
.lesson {
  animation: page-in 0.45s ease both;
}
/* 页面入场关键帧 */
@keyframes page-in {
  from { opacity: 0; transform: translateY(8px); }
  to { opacity: 1; transform: none; }
}
.stat-chip {
  display: inline-flex;
  align-items: center;
  gap: 4px;
  height: 30px;
  padding: 0 12px;
  border-radius: 9px;
  background: var(--bg-card);
  border: 1px solid var(--border);
  font-size: 11.5px;
  color: var(--text-3);
}
.stat-chip b { color: var(--text-1); font-size: 13px; }
/* 工作台栅格：左栏固定 340px，右栏自适应 */
.studio-grid {
  display: grid;
  grid-template-columns: 340px minmax(0, 1fr);
  gap: 16px;
  align-items: start;
}
/* 参数卡：吸附在顶部，右栏长文档滚动时保持可见 */
.config-card {
  padding: 16px 16px 14px;
  position: sticky;
  top: 12px;
}
.field {
  margin-bottom: 12px;
}
.field > label {
  display: block;
  font-size: 12px;
  font-weight: 600;
  color: var(--text-2);
  margin-bottom: 6px;
}
.field-row {
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: 10px;
}
.opt-meta {
  float: right;
  font-size: 11px;
  color: var(--text-3);
  margin-left: 16px;
}
.tmpl-list {
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: 8px;
}
.tmpl-item {
  text-align: left;
  padding: 9px 10px;
  border-radius: 10px;
  border: 1px solid var(--border);
  background: var(--bg-soft);
  cursor: pointer;
  transition: border-color 0.2s ease, background 0.2s ease, transform 0.2s ease;
}
.tmpl-item b {
  display: block;
  font-size: 12.5px;
  color: var(--text-1);
}
.tmpl-item span {
  display: block;
  margin-top: 3px;
  font-size: 10.5px;
  line-height: 1.45;
  color: var(--text-3);
}
.tmpl-item:hover {
  transform: translateY(-1px);
  border-color: var(--brand-300);
}
/* 模板卡选中态：品牌描边 + 浅绿底 + 柔和投影 */
.tmpl-item.active {
  border-color: var(--brand-500);
  background: var(--brand-50);
  box-shadow: 0 4px 14px rgba(18, 160, 133, 0.12);
}
.gen-btn {
  width: 100%;
  margin-top: 2px;
}
.recent {
  margin-top: 16px;
  border-top: 1px dashed var(--border);
  padding-top: 12px;
}
.recent-title {
  font-size: 12px;
  font-weight: 600;
  color: var(--text-2);
  margin-bottom: 8px;
}
.recent-row {
  width: 100%;
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
  padding: 8px 9px;
  border-radius: 9px;
  border: 1px solid transparent;
  background: transparent;
  text-align: left;
  cursor: pointer;
  transition: background 0.18s ease, border-color 0.18s ease;
}
.recent-row:hover {
  background: var(--bg-soft);
  border-color: var(--border);
}
.recent-row b {
  display: block;
  font-size: 12px;
  color: var(--text-1);
  font-weight: 600;
}
.recent-row span {
  display: block;
  margin-top: 2px;
  font-size: 10.5px;
  color: var(--text-3);
}
/* 教案预览卡：最小高度保证加载遮罩与空态不塌陷 */
.plan-card {
  padding: 20px 22px 18px;
  min-height: 640px;
}
.plan-head {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 16px;
  padding-bottom: 16px;
  border-bottom: 1px dashed var(--border);
}
.plan-eyebrow {
  display: inline-flex;
  align-items: center;
  gap: 7px;
  font-size: 11px;
  letter-spacing: 0.08em;
  color: var(--brand-700);
  font-weight: 600;
}
.plan-head h2 {
  margin: 6px 0 8px;
  font-size: 21px;
  letter-spacing: -0.02em;
}
.plan-meta {
  display: flex;
  flex-wrap: wrap;
  gap: 8px 14px;
  font-size: 12px;
  color: var(--text-3);
}
.plan-badges {
  display: flex;
  gap: 6px;
  flex-wrap: wrap;
  justify-content: flex-end;
}
.block {
  margin-top: 18px;
}
.block-title {
  display: flex;
  align-items: center;
  gap: 8px;
  font-size: 14px;
  font-weight: 650;
  margin-bottom: 10px;
}
.block-idx {
  font-size: 10.5px;
  font-weight: 700;
  color: var(--brand-700);
  background: var(--brand-50);
  border-radius: 6px;
  padding: 2px 6px;
  letter-spacing: 0.06em;
}
.obj-list {
  display: grid;
  gap: 8px;
}
.obj-item {
  display: flex;
  gap: 10px;
  padding: 10px 12px;
  border-radius: 11px;
  background: var(--bg-soft);
  border: 1px solid var(--border);
}
.obj-no {
  width: 20px;
  height: 20px;
  flex: none;
  display: grid;
  place-items: center;
  border-radius: 6px;
  background: var(--brand-500);
  color: #fff;
  font-size: 11px;
  font-weight: 700;
}
.obj-item p {
  margin: 0;
  font-size: 12.5px;
  line-height: 1.6;
  color: var(--text-2);
}
.kd-grid {
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: 12px;
  margin-top: 16px;
}
.kd-box {
  padding: 12px 14px;
  border-radius: 12px;
  background: rgba(18, 160, 133, 0.06);
  border: 1px solid rgba(18, 160, 133, 0.18);
}
.kd-box.hard {
  background: rgba(245, 158, 11, 0.07);
  border-color: rgba(245, 158, 11, 0.22);
}
.kd-title {
  display: flex;
  align-items: center;
  gap: 6px;
  font-size: 12.5px;
  font-weight: 650;
  color: var(--text-1);
  margin-bottom: 6px;
}
.kd-box ul,
.board-item ul {
  margin: 0;
  padding-left: 16px;
}
.kd-box li,
.board-item li {
  font-size: 12px;
  line-height: 1.7;
  color: var(--text-2);
}
.phase-line {
  display: grid;
  gap: 10px;
}
/* 教学环节条目：按行内 animationDelay 错峰自左滑入 */
.phase-item {
  display: flex;
  gap: 12px;
  padding: 11px 13px;
  border-radius: 12px;
  border: 1px solid var(--border);
  background: var(--bg-card);
  animation: phase-in 0.4s ease both;
}
/* 教学环节入场关键帧：X 轴 -6px → 0 */
@keyframes phase-in {
  from { opacity: 0; transform: translateX(-6px); }
  to { opacity: 1; transform: none; }
}
.phase-no {
  width: 24px;
  height: 24px;
  flex: none;
  display: grid;
  place-items: center;
  border-radius: 8px;
  background: var(--brand-50);
  color: var(--brand-700);
  font-size: 12px;
  font-weight: 700;
}
.phase-body {
  flex: 1;
  min-width: 0;
}
.phase-top {
  display: flex;
  align-items: center;
  gap: 8px;
  flex-wrap: wrap;
}
.phase-top b {
  font-size: 13px;
}
.agent-tag {
  display: inline-flex;
  align-items: center;
  gap: 4px;
  font-size: 10.5px;
  color: var(--violet-700, #5b4dd6);
  background: rgba(109, 94, 248, 0.1);
  border-radius: 6px;
  padding: 2px 7px;
}
.phase-body ul {
  margin: 6px 0 0;
  padding-left: 16px;
}
.phase-body li {
  font-size: 12px;
  line-height: 1.65;
  color: var(--text-2);
}
.layer-grid {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 10px;
}
/* 分层任务卡：基础(绿)/进阶(紫)/挑战(橙) 用顶部边框色区分难度 */
.layer-card {
  padding: 12px 13px;
  border-radius: 12px;
  border: 1px solid var(--border);
  background: var(--bg-soft);
}
.layer-card.lv-基础 { border-top: 2px solid #12a085; }
.layer-card.lv-进阶 { border-top: 2px solid #6d5ef8; }
.layer-card.lv-挑战 { border-top: 2px solid #f59e0b; }
.layer-head {
  display: flex;
  align-items: center;
  gap: 7px;
  margin-bottom: 6px;
}
.layer-head b {
  font-size: 12px;
  line-height: 1.4;
}
.layer-tag {
  flex: none;
  font-size: 10px;
  font-weight: 700;
  padding: 2px 6px;
  border-radius: 5px;
  background: var(--bg-card);
  border: 1px solid var(--border);
  color: var(--text-2);
}
.layer-card p {
  margin: 0;
  font-size: 11.5px;
  line-height: 1.6;
  color: var(--text-3);
}
.layer-res {
  display: flex;
  flex-wrap: wrap;
  gap: 4px;
  margin-top: 8px;
}
.layer-res span {
  font-size: 10px;
  padding: 2px 6px;
  border-radius: 5px;
  background: var(--bg-card);
  border: 1px solid var(--border);
  color: var(--text-3);
}
.two-col {
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: 12px;
  margin-top: 18px;
}
.soft-block {
  padding: 13px 14px;
  border-radius: 12px;
  background: var(--bg-soft);
  border: 1px solid var(--border);
}
.soft-block .block-title {
  margin-bottom: 8px;
  font-size: 13px;
}
.res-list {
  display: grid;
  gap: 8px;
}
.res-row {
  display: flex;
  gap: 8px;
  align-items: flex-start;
}
.res-type {
  flex: none;
  font-size: 10px;
  padding: 2px 6px;
  border-radius: 5px;
  background: var(--brand-50);
  color: var(--brand-700);
  font-weight: 600;
}
.res-row b {
  display: block;
  font-size: 12px;
  color: var(--text-1);
}
.res-row span {
  display: block;
  margin-top: 1px;
  font-size: 10.5px;
  color: var(--text-3);
}
.board-item b {
  font-size: 12px;
  color: var(--text-1);
}
.hw-list {
  display: grid;
  gap: 6px;
}
.hw-item {
  display: flex;
  gap: 8px;
  font-size: 12px;
  line-height: 1.6;
  color: var(--text-2);
}
.hw-no {
  flex: none;
  width: 18px;
  height: 18px;
  display: grid;
  place-items: center;
  border-radius: 5px;
  background: var(--bg-card);
  border: 1px solid var(--border);
  font-size: 10px;
  color: var(--text-3);
}
/* AI 备课建议框：紫绿渐变浅底 + 虚线边框 */
.ai-box {
  margin-top: 16px;
  padding: 13px 15px;
  border-radius: 12px;
  background: linear-gradient(135deg, rgba(109, 94, 248, 0.08), rgba(18, 160, 133, 0.06));
  border: 1px dashed rgba(109, 94, 248, 0.28);
}
.ai-head {
  display: flex;
  align-items: center;
  gap: 6px;
  font-size: 12.5px;
  font-weight: 650;
  color: var(--violet-700, #5b4dd6);
  margin-bottom: 6px;
}
.ai-box ul {
  margin: 0;
  padding-left: 16px;
}
.ai-box li {
  font-size: 12px;
  line-height: 1.7;
  color: var(--text-2);
}
.plan-empty {
  min-height: 520px;
  display: grid;
  place-content: center;
  text-align: center;
  color: var(--text-3);
}
.plan-empty .el-icon {
  font-size: 42px;
  color: var(--brand-400);
}
.plan-empty h3 {
  margin: 12px 0 6px;
  color: var(--text-1);
}
.plan-empty p {
  margin: 0;
  font-size: 12.5px;
}
/* 响应式：1280px 以下取消左右分栏与吸附；720px 以下多列区块全部单列 */
@media (max-width: 1280px) {
  .studio-grid {
    grid-template-columns: 1fr;
  }
  .config-card {
    position: static;
  }
}
@media (max-width: 720px) {
  .kd-grid,
  .two-col,
  .layer-grid,
  .field-row {
    grid-template-columns: 1fr;
  }
  .plan-head {
    flex-direction: column;
  }
}
/* 无障碍：减少动效偏好下关闭页面与环节入场动画 */
@media (prefers-reduced-motion: reduce) {
  .lesson,
  .phase-item {
    animation: none;
  }
}
</style>
