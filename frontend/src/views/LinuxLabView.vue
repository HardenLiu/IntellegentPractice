<template>
  <div class="page-container lab-page">
    <div class="page-header">
      <div>
        <h1>{{ pageTitle }}</h1>
        <p>在模拟的医院服务器终端中练习命令，完成实验任务并获得状态驱动评分。</p>
      </div>
      <el-select v-model="selectedEnvId" class="env-select" @change="onEnvChange">
        <el-option v-for="e in environments" :key="e.id" :label="e.name" :value="e.id" />
      </el-select>
    </div>

    <div class="lab-layout">
      <!-- 左侧：任务列表 + 会话 -->
      <aside class="lab-side">
        <div class="medops-card">
          <div class="card-head">
            <h3 class="medops-card__title"><el-icon><Monitor /></el-icon> 实验任务</h3>
            <el-button size="small" text type="primary" @click="freePractice">自由练习</el-button>
          </div>
          <div v-if="loading" class="text-muted">加载中...</div>
          <div v-else-if="tasks.length === 0" class="text-muted">暂无任务</div>
          <div v-else class="task-list">
            <div
              v-for="t in tasks"
              :key="t.id"
              class="task-item"
              :class="{ active: selectedTask?.id === t.id }"
              @click="selectTask(t)"
            >
              <div class="task-item__head">
                <span class="task-item__title">{{ t.title }}</span>
                <el-tag size="small" effect="plain">{{ difficultyLabel(t.difficultyLevel) }}</el-tag>
              </div>
              <div class="task-item__obj text-muted">{{ t.objective }}</div>
              <div class="task-item__meta">
                <span class="text-muted">满分 {{ t.score }}</span>
                <el-button size="small" type="primary" @click.stop="startTask(t)">开始任务</el-button>
              </div>
            </div>
          </div>
        </div>

        <div class="medops-card">
          <h3 class="medops-card__title"><el-icon><DataLine /></el-icon> 当前会话</h3>
          <div v-if="!session" class="text-muted">尚未开始任务，终端处于自由练习模式。</div>
          <div v-else class="session-body">
            <div class="session-row"><span class="text-muted">环境</span><span>{{ session.environmentName }}</span></div>
            <div class="session-row"><span class="text-muted">任务</span><span>{{ session.taskTitle || '自由练习' }}</span></div>
            <div class="session-row">
              <span class="text-muted">状态</span>
              <span>
                <span class="status-dot" :class="session.status === 'COMPLETED' ? 'stopped' : 'running'"></span>
                {{ session.status === 'COMPLETED' ? '已完成' : '进行中' }}
              </span>
            </div>
            <div v-if="session.score != null" class="session-row">
              <span class="text-muted">得分</span><span class="text-accent">{{ session.score }}</span>
            </div>
            <div class="session-actions">
              <el-button v-if="session.status === 'RUNNING'" type="success" size="small" @click="finishSession">完成并提交</el-button>
              <el-button v-if="session.status === 'RUNNING'" size="small" @click="resetSession">重置环境</el-button>
            </div>
          </div>
        </div>

        <div class="medops-card" v-if="session">
          <div class="card-head">
            <h3 class="medops-card__title"><el-icon><Camera /></el-icon> 快照</h3>
            <el-button size="small" text type="primary" @click="createSnapshot">保存快照</el-button>
          </div>
          <div v-if="snapshots.length === 0" class="text-muted">暂无快照</div>
          <div v-else class="snapshot-list">
            <div v-for="s in snapshots" :key="s.id" class="snapshot-item">
              <span class="text-ellipsis">{{ s.name }}</span>
              <el-button size="small" text type="primary" @click="restoreSnapshot(s)">恢复</el-button>
            </div>
          </div>
        </div>
      </aside>

      <!-- 右侧：服务器状态 + 任务详情 + 终端 -->
      <section class="lab-main">
        <div class="medops-card server-state" v-if="serverState">
          <div class="server-head">
            <div>
              <span class="server-name">{{ serverState.environmentName }}</span>
              <span class="text-muted server-meta">{{ serverState.hostname }} · {{ serverState.ip }} · {{ serverState.os }}</span>
            </div>
            <span class="text-muted server-user">{{ serverState.currentUser }}@{{ serverState.hostname }}:{{ serverState.cwd }}</span>
          </div>
          <div class="metric-row">
            <div class="metric">
              <span class="metric__label">CPU</span>
              <el-progress :percentage="Math.round(serverState.cpuUsage)" :stroke-width="8" :color="usageColor(serverState.cpuUsage)" />
              <span class="metric__value">{{ serverState.cpuUsage.toFixed(1) }}% / {{ serverState.cpuCount }} 核</span>
            </div>
            <div class="metric">
              <span class="metric__label">内存</span>
              <el-progress :percentage="memPercent" :stroke-width="8" :color="usageColor(memPercent)" />
              <span class="metric__value">{{ fmtMb(serverState.memUsedMb) }} / {{ fmtMb(serverState.memTotalMb) }}</span>
            </div>
            <div class="metric">
              <span class="metric__label">磁盘</span>
              <el-progress :percentage="diskPercent" :stroke-width="8" :color="usageColor(diskPercent)" />
              <span class="metric__value">{{ fmtMb(serverState.diskUsedMb) }} / {{ fmtMb(serverState.diskTotalMb) }}</span>
            </div>
          </div>
          <div class="service-list">
            <div v-for="s in serverState.services" :key="s.name" class="service-item">
              <span class="status-dot" :class="s.running ? 'running' : 'stopped'"></span>
              <span class="service-name">{{ s.name }}</span>
              <el-tag v-if="s.health === 'degraded:mysql' || s.health.startsWith('degraded')" size="small" type="warning" effect="plain">降级</el-tag>
              <span class="text-muted service-ports">{{ s.ports.length ? '端口 ' + s.ports.join(', ') : '' }}</span>
            </div>
          </div>
        </div>

        <div class="medops-card task-detail" v-if="selectedTask">
          <h3 class="medops-card__title">{{ selectedTask.title }}</h3>
          <div class="detail-grid">
            <div class="detail-block">
              <div class="detail-label">实验目标</div>
              <div class="detail-text">{{ selectedTask.objective }}</div>
            </div>
            <div class="detail-block" v-if="selectedTask.background">
              <div class="detail-label">背景说明</div>
              <div class="detail-text">{{ selectedTask.background }}</div>
            </div>
            <div class="detail-block" v-if="selectedTask.symptom">
              <div class="detail-label">故障现象</div>
              <div class="detail-text">{{ selectedTask.symptom }}</div>
            </div>
            <div class="detail-block" v-if="selectedTask.hints">
              <div class="detail-label">操作提示</div>
              <div class="detail-text hint-text">{{ selectedTask.hints }}</div>
            </div>
          </div>
        </div>

        <div class="medops-card terminal-card">
          <div class="terminal-bar">
            <div class="terminal-bar__dots"><span></span><span></span><span></span></div>
            <span class="terminal-bar__title">{{ serverState ? serverState.currentUser + '@' + serverState.hostname : 'terminal' }}</span>
            <span class="terminal-bar__hint">仅模拟命令 · 不执行宿主机 Shell</span>
          </div>
          <div class="terminal-body">
            <TerminalPanel :session-id="session?.id ?? null" :env-code="currentEnvCode" />
          </div>
        </div>
      </section>
    </div>

    <!-- 评分结果弹窗 -->
    <el-dialog v-model="showScore" title="任务评分结果" width="560px">
      <div v-if="scoreDetail" class="score-dialog">
        <div class="score-head">
          <div class="score-num" :class="scoreDetail.completed ? 'pass' : 'fail'">{{ scoreDetail.score }}</div>
          <div class="score-status">
            <div class="score-title">{{ scoreDetail.completed ? '✅ 任务完成' : '⏳ 未完全达成目标状态' }}</div>
            <div class="text-muted">满分基于最终状态与操作命令综合评定</div>
          </div>
        </div>
        <div class="score-breakdown">
          <div class="breakdown-item">
            <span class="breakdown-label">最终状态</span>
            <span class="breakdown-val">{{ scoreDetail.stateScore }} / {{ scoreDetail.stateTotal }}</span>
          </div>
          <div class="breakdown-item">
            <span class="breakdown-label">处理操作</span>
            <span class="breakdown-val">{{ scoreDetail.operationScore }} / {{ scoreDetail.operationTotal }}</span>
          </div>
          <div class="breakdown-item">
            <span class="breakdown-label">故障定位</span>
            <span class="breakdown-val">{{ scoreDetail.diagnosisScore }} / {{ scoreDetail.diagnosisTotal }}</span>
          </div>
          <div class="breakdown-item">
            <span class="breakdown-label">验证命令</span>
            <span class="breakdown-val">{{ scoreDetail.verifyScore }} / {{ scoreDetail.verifyTotal }}</span>
          </div>
        </div>
        <div v-if="scoreDetail.unmetConditions.length" class="unmet">
          <div class="detail-label">未达成条件</div>
          <ul class="unmet-list">
            <li v-for="(c, i) in scoreDetail.unmetConditions" :key="i">{{ c }}</li>
          </ul>
        </div>
        <div v-if="scoreDetail.solution" class="solution">
          <div class="detail-label">参考解析</div>
          <div class="detail-text">{{ scoreDetail.solution }}</div>
        </div>
      </div>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { computed, onBeforeUnmount, onMounted, ref } from 'vue'
import { useRoute } from 'vue-router'
import { ElMessage } from 'element-plus'
import {
  apiLabEnvironments, apiLabTasks, apiActiveSession, apiStartSession, apiFinishSession,
  apiLabServerState, apiLabReset, apiLabSnapshots, apiLabCreateSnapshot, apiLabRestoreSnapshot
} from '@/api/lab'
import TerminalPanel from '@/components/TerminalPanel.vue'
import type { LabEnvironment, LabTask, LabSession, ServerState, ScoreDetail, LabSnapshot } from '@/types'

const route = useRoute()
const loading = ref(true)
const environments = ref<LabEnvironment[]>([])
const selectedEnvId = ref<number | null>(null)
const tasks = ref<LabTask[]>([])
const selectedTask = ref<LabTask | null>(null)
const session = ref<LabSession | null>(null)
const serverState = ref<ServerState | null>(null)
const snapshots = ref<LabSnapshot[]>([])
const scoreDetail = ref<ScoreDetail | null>(null)
const showScore = ref(false)

let refreshTimer: number | null = null

const pageTitle = computed(() => {
  const code = route.params.envCode as string | undefined
  if (code) {
    const env = environments.value.find((e) => e.code === code)
    if (env) return env.name
  }
  const current = environments.value.find((e) => e.id === selectedEnvId.value)
  return current ? current.name : '运维实验室'
})

const currentEnvCode = computed(() => environments.value.find((e) => e.id === selectedEnvId.value)?.code ?? null)

const memPercent = computed(() => {
  const s = serverState.value
  if (!s || !s.memTotalMb) return 0
  return Math.round((s.memUsedMb / s.memTotalMb) * 100)
})

const diskPercent = computed(() => {
  const s = serverState.value
  if (!s || !s.diskTotalMb) return 0
  return Math.round((s.diskUsedMb / s.diskTotalMb) * 100)
})

onMounted(async () => {
  try {
    environments.value = await apiLabEnvironments()
    if (environments.value.length) {
      const code = route.params.envCode as string | undefined
      const target = code ? environments.value.find((e) => e.code === code) : null
      selectedEnvId.value = target ? target.id : environments.value[0].id
      tasks.value = await apiLabTasks(selectedEnvId.value)
    }
    // 只取当前环境的会话，任务详情也必须来自该会话，保证「描述」与「终端」是同一个任务
    session.value = await apiActiveSession(selectedEnvId.value)
    syncSelectedTask()
    await refreshServerState()
  } finally {
    loading.value = false
  }
  startAutoRefresh()
})

onBeforeUnmount(() => stopAutoRefresh())

async function onEnvChange() {
  if (!selectedEnvId.value) return
  tasks.value = await apiLabTasks(selectedEnvId.value)
  session.value = await apiActiveSession(selectedEnvId.value)
  syncSelectedTask()
  await refreshServerState()
}

/** 任务详情跟随当前会话：会话里的任务优先，否则显示任务列表第一项。 */
function syncSelectedTask() {
  const taskId = session.value?.taskId ?? null
  selectedTask.value = taskId == null ? (tasks.value[0] ?? null) : (tasks.value.find((t) => t.id === taskId) ?? null)
}

function selectTask(t: LabTask) {
  // 会话进行中时详情锁定为会话的任务：点别的卡片只是预览，不会让描述与终端环境错配
  if (session.value && session.value.status === 'RUNNING') {
    ElMessage.info('当前任务进行中，先完成并提交，再查看其他任务')
    return
  }
  selectedTask.value = t
}

async function startTask(task: LabTask) {
  if (!selectedEnvId.value) return
  session.value = await apiStartSession(selectedEnvId.value, task.id)
  selectedTask.value = task
  ElMessage.success(`已开始任务「${task.title}」`)
  await refreshServerState()
}

async function freePractice() {
  if (!selectedEnvId.value) return
  session.value = await apiStartSession(selectedEnvId.value, null)
  selectedTask.value = null
  ElMessage.success('已进入自由练习模式')
  await refreshServerState()
}

async function finishSession() {
  if (!session.value) return
  scoreDetail.value = await apiFinishSession(session.value.id)
  session.value = await apiActiveSession(selectedEnvId.value)
  syncSelectedTask()
  showScore.value = true
  await refreshServerState()
}

async function resetSession() {
  if (!session.value) return
  session.value = await apiLabReset(session.value.id)
  ElMessage.success('环境已重置')
  await refreshServerState()
}

async function refreshServerState() {
  if (!session.value) {
    serverState.value = null
    snapshots.value = []
    return
  }
  try {
    serverState.value = await apiLabServerState(session.value.id)
    snapshots.value = await apiLabSnapshots(session.value.id)
  } catch {
    /* 会话可能已失效 */
  }
}

async function createSnapshot() {
  if (!session.value) return
  const snap = await apiLabCreateSnapshot(session.value.id, '快照 ' + new Date().toLocaleTimeString())
  ElMessage.success('快照已保存')
  snapshots.value = await apiLabSnapshots(session.value.id)
  void snap
}

async function restoreSnapshot(s: LabSnapshot) {
  if (!session.value) return
  await apiLabRestoreSnapshot(session.value.id, s.id)
  ElMessage.success('已恢复快照')
  await refreshServerState()
}

function startAutoRefresh() {
  stopAutoRefresh()
  refreshTimer = window.setInterval(() => {
    if (session.value && session.value.status === 'RUNNING') refreshServerState()
  }, 3000)
}

function stopAutoRefresh() {
  if (refreshTimer) {
    clearInterval(refreshTimer)
    refreshTimer = null
  }
}

function difficultyLabel(d: string) {
  const map: Record<string, string> = { BEGINNER: '入门', INTERMEDIATE: '进阶', ADVANCED: '高级' }
  return map[d] ?? d
}

function usageColor(pct: number) {
  if (pct > 90) return '#ef5350'
  if (pct > 70) return '#f0a54c'
  return '#2dd4a8'
}

function fmtMb(mb: number) {
  if (mb >= 1024) return (mb / 1024).toFixed(1) + ' GB'
  return Math.round(mb) + ' MB'
}
</script>

<style scoped>
.lab-page {
  max-width: 1500px;
}

.page-header {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
}

.env-select {
  width: 220px;
}

.lab-layout {
  display: grid;
  grid-template-columns: 330px 1fr;
  gap: 16px;
  align-items: start;
}

.lab-side,
.lab-main {
  display: flex;
  flex-direction: column;
  gap: 16px;
}

.card-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
}

.task-list {
  display: flex;
  flex-direction: column;
  gap: 10px;
}

.task-item {
  padding: 10px 12px;
  border: 1px solid var(--medops-border);
  border-radius: 6px;
  background: var(--medops-panel-2);
  cursor: pointer;
  transition: border-color 0.15s;
}

.task-item:hover,
.task-item.active {
  border-color: var(--medops-accent-dim);
}

.task-item__head {
  display: flex;
  align-items: center;
  justify-content: space-between;
}

.task-item__title {
  font-weight: 600;
  color: var(--medops-text);
}

.task-item__obj {
  font-size: 12px;
  margin: 6px 0;
  line-height: 1.5;
}

.task-item__meta {
  display: flex;
  align-items: center;
  justify-content: space-between;
  font-size: 12px;
}

.session-body {
  display: flex;
  flex-direction: column;
  gap: 8px;
}

.session-row {
  display: flex;
  justify-content: space-between;
  align-items: center;
  font-size: 13px;
}

.session-actions {
  display: flex;
  gap: 8px;
  margin-top: 4px;
}

.snapshot-list {
  display: flex;
  flex-direction: column;
  gap: 6px;
}

.snapshot-item {
  display: flex;
  align-items: center;
  justify-content: space-between;
  font-size: 13px;
  padding: 4px 8px;
  border: 1px solid var(--medops-border);
  border-radius: 4px;
}

.text-ellipsis {
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.server-state {
  padding: 14px 16px;
}

.server-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: 12px;
}

.server-name {
  font-weight: 700;
  font-size: 15px;
  color: var(--medops-text);
  margin-right: 10px;
}

.server-meta {
  font-size: 12px;
}

.server-user {
  font-size: 12px;
  font-family: 'JetBrains Mono', Consolas, monospace;
}

.metric-row {
  display: grid;
  grid-template-columns: repeat(3, 1fr);
  gap: 16px;
  margin-bottom: 12px;
}

.metric {
  display: flex;
  flex-direction: column;
  gap: 4px;
}

.metric__label {
  font-size: 12px;
  color: var(--medops-text-muted);
}

.metric__value {
  font-size: 12px;
  color: var(--medops-text-muted);
}

.service-list {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
  border-top: 1px solid var(--medops-border);
  padding-top: 10px;
}

.service-item {
  display: flex;
  align-items: center;
  gap: 6px;
  font-size: 13px;
  padding: 4px 10px;
  border: 1px solid var(--medops-border);
  border-radius: 4px;
  background: var(--medops-panel-2);
}

.service-name {
  font-family: 'JetBrains Mono', Consolas, monospace;
}

.service-ports {
  font-size: 11px;
}

.status-dot {
  width: 8px;
  height: 8px;
  border-radius: 50%;
  display: inline-block;
}

.status-dot.running {
  background: #2dd4a8;
}

.status-dot.stopped {
  background: #ef5350;
}

.task-detail {
  padding: 14px 16px;
}

.detail-grid {
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: 12px;
  margin-top: 8px;
}

.detail-block {
  font-size: 13px;
}

.detail-label {
  font-size: 12px;
  font-weight: 600;
  color: var(--medops-accent);
  margin-bottom: 4px;
}

.detail-text {
  color: var(--medops-text);
  line-height: 1.6;
  white-space: pre-wrap;
}

.hint-text {
  color: #f0a54c;
}

.terminal-card {
  padding: 0;
  overflow: hidden;
  display: flex;
  flex-direction: column;
  height: 460px;
}

.terminal-bar {
  display: flex;
  align-items: center;
  gap: 12px;
  padding: 10px 14px;
  background: var(--medops-panel-2);
  border-bottom: 1px solid var(--medops-border);
}

.terminal-bar__dots {
  display: flex;
  gap: 6px;
}

.terminal-bar__dots span {
  width: 11px;
  height: 11px;
  border-radius: 50%;
  background: #f0a54c;
}

.terminal-bar__dots span:first-child {
  background: #ef5350;
}

.terminal-bar__dots span:last-child {
  background: #2dd4a8;
}

.terminal-bar__title {
  font-size: 12px;
  color: var(--medops-text-muted);
}

.terminal-bar__hint {
  margin-left: auto;
  font-size: 11px;
  color: #55706c;
}

.terminal-body {
  flex: 1;
  min-height: 0;
  position: relative;
  overflow: hidden;
}

.score-dialog {
  display: flex;
  flex-direction: column;
  gap: 16px;
}

.score-head {
  display: flex;
  align-items: center;
  gap: 18px;
}

.score-num {
  font-size: 42px;
  font-weight: 700;
  min-width: 90px;
  text-align: center;
}

.score-num.pass {
  color: #2dd4a8;
}

.score-num.fail {
  color: #f0a54c;
}

.score-title {
  font-size: 16px;
  font-weight: 600;
  margin-bottom: 4px;
}

.score-breakdown {
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: 8px;
}

.breakdown-item {
  display: flex;
  justify-content: space-between;
  padding: 8px 12px;
  border: 1px solid var(--medops-border);
  border-radius: 4px;
  font-size: 13px;
}

.unmet-list {
  margin: 4px 0 0;
  padding-left: 18px;
  font-size: 13px;
  color: #f0a54c;
}

@media (max-width: 1000px) {
  .lab-layout {
    grid-template-columns: 1fr;
  }

  .metric-row {
    grid-template-columns: 1fr;
  }

  .detail-grid {
    grid-template-columns: 1fr;
  }
}
</style>
