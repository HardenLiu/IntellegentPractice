<template>
  <div class="page-container lab-page">
    <div class="page-header">
      <h1>Linux 实验室</h1>
      <p>在模拟的医院服务器终端中练习 Linux 命令，完成实验任务并获得评分。</p>
    </div>

    <div class="lab-layout">
      <aside class="lab-side">
        <div class="medops-card">
          <h3 class="medops-card__title">
            <el-icon><Monitor /></el-icon> 实验任务
          </h3>
          <div v-if="loading" class="text-muted">加载中...</div>
          <div v-else-if="tasks.length === 0" class="text-muted">暂无任务</div>
          <div v-else class="task-list">
            <div
              v-for="t in tasks"
              :key="t.id"
              class="task-item"
              :class="{ active: session?.taskId === t.id && session?.status === 'RUNNING' }"
            >
              <div class="task-item__head">
                <span class="task-item__title">{{ t.title }}</span>
                <el-tag size="small" effect="plain">{{ difficultyLabel(t.difficultyLevel) }}</el-tag>
              </div>
              <div class="task-item__obj text-muted">{{ t.objective }}</div>
              <div class="task-item__meta">
                <span class="text-muted">满分 {{ t.score }}</span>
                <el-button size="small" type="primary" text @click="startTask(t)">开始任务</el-button>
              </div>
            </div>
          </div>
        </div>

        <div class="medops-card session-card">
          <h3 class="medops-card__title">
            <el-icon><DataLine /></el-icon> 当前会话
          </h3>
          <div v-if="!session" class="text-muted">
            尚未开始任务，终端处于自由练习模式。
          </div>
          <div v-else class="session-body">
            <div class="session-row">
              <span class="text-muted">环境</span><span>{{ session.environmentName }}</span>
            </div>
            <div class="session-row">
              <span class="text-muted">任务</span><span>{{ session.taskTitle || '自由练习' }}</span>
            </div>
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
            <el-button
              v-if="session.status === 'RUNNING'"
              type="success"
              size="small"
              style="width: 100%"
              @click="finishSession"
            >
              完成并提交
            </el-button>
          </div>
        </div>
      </aside>

      <section class="lab-terminal medops-card">
        <div class="terminal-bar">
          <div class="terminal-bar__dots"><span></span><span></span><span></span></div>
          <span class="terminal-bar__title">medops@medops-server</span>
          <span class="terminal-bar__hint">仅模拟命令 · 不执行宿主机 Shell</span>
        </div>
        <div class="terminal-body">
          <TerminalPanel :session-id="session?.id ?? null" />
        </div>
      </section>
    </div>
  </div>
</template>

<script setup lang="ts">
import { onMounted, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { apiLabEnvironments, apiLabTasks, apiActiveSession, apiStartSession, apiFinishSession } from '@/api/lab'
import TerminalPanel from '@/components/TerminalPanel.vue'
import type { LabTask, LabSession } from '@/types'

const loading = ref(true)
const tasks = ref<LabTask[]>([])
const session = ref<LabSession | null>(null)

let environmentId = 0

onMounted(async () => {
  try {
    const environments = await apiLabEnvironments()
    const linuxEnv = environments.find((e) => e.type === 'LINUX') ?? environments[0]
    if (linuxEnv) {
      environmentId = linuxEnv.id
      tasks.value = await apiLabTasks(linuxEnv.id)
    }
    session.value = await apiActiveSession()
  } finally {
    loading.value = false
  }
})

async function startTask(task: LabTask) {
  if (!environmentId) return
  session.value = await apiStartSession(environmentId, task.id)
  ElMessage.success(`已开始任务「${task.title}」`)
}

async function finishSession() {
  if (!session.value) return
  const s = await apiFinishSession(session.value.id)
  session.value = s
  if (s.score != null) {
    ElMessage.success(`任务完成，得分 ${s.score}`)
  } else {
    ElMessage.success('任务已提交')
  }
}

function difficultyLabel(d: string) {
  const map: Record<string, string> = {
    BEGINNER: '入门',
    INTERMEDIATE: '进阶',
    ADVANCED: '高级'
  }
  return map[d] ?? d
}
</script>

<style scoped>
.lab-page {
  max-width: 1400px;
}

.lab-layout {
  display: grid;
  grid-template-columns: 320px 1fr;
  gap: 16px;
  align-items: start;
}

.lab-side {
  display: flex;
  flex-direction: column;
  gap: 16px;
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
  transition: border-color 0.15s;
}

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

.lab-terminal {
  padding: 0;
  overflow: hidden;
  display: flex;
  flex-direction: column;
  height: 620px;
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
}

@media (max-width: 900px) {
  .lab-layout {
    grid-template-columns: 1fr;
  }
}
</style>
