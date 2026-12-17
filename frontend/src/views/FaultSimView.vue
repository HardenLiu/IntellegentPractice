<template>
  <div class="page-container">
    <div class="page-header">
      <h1>故障模拟中心</h1>
      <p>选择真实故障场景，在模拟医院服务器中定位并恢复，演练结束后获得状态驱动评分。</p>
    </div>

    <div v-if="loading" class="loading-wrap"><el-skeleton :rows="6" animated /></div>

    <template v-else>
      <div class="scenario-grid">
        <div v-for="s in scenarios" :key="s.taskId" class="medops-card scenario-card">
          <div class="scenario-card__head">
            <el-tag :type="envTag(s.environmentCode)" size="small" effect="plain">{{ s.environmentName }}</el-tag>
            <el-tag size="small" effect="plain">{{ difficultyLabel(s.difficultyLevel) }}</el-tag>
          </div>
          <h3 class="scenario-card__title">{{ s.title }}</h3>
          <p class="text-muted scenario-card__desc">{{ s.description }}</p>
          <div class="scenario-card__meta">
            <div class="meta-line"><span class="meta-label">故障现象</span><span class="meta-val">{{ s.symptom || '—' }}</span></div>
            <div class="meta-line"><span class="meta-label">满分</span><span class="meta-val text-accent">{{ s.score }}</span></div>
          </div>
          <el-button type="primary" class="scenario-card__btn" :loading="startingId === s.taskId" @click="startDrill(s)">
            开始演练
          </el-button>
        </div>
      </div>

      <div class="medops-card history-card">
        <h3 class="medops-card__title"><el-icon><Clock /></el-icon> 演练历史</h3>
        <el-empty v-if="history.length === 0" description="暂无演练记录" :image-size="60" />
        <el-table v-else :data="history" size="small">
          <el-table-column prop="environmentName" label="环境" width="140" />
          <el-table-column prop="taskTitle" label="任务" min-width="200">
            <template #default="{ row }">{{ row.taskTitle || '自由练习' }}</template>
          </el-table-column>
          <el-table-column prop="status" label="状态" width="100">
            <template #default="{ row }">
              <el-tag :type="row.status === 'COMPLETED' ? 'success' : 'info'" size="small">{{ row.status === 'COMPLETED' ? '已完成' : '进行中' }}</el-tag>
            </template>
          </el-table-column>
          <el-table-column prop="score" label="得分" width="90">
            <template #default="{ row }"><span class="text-accent">{{ row.score ?? '—' }}</span></template>
          </el-table-column>
          <el-table-column prop="startedAt" label="开始时间" width="180" />
        </el-table>
      </div>
    </template>
  </div>
</template>

<script setup lang="ts">
import { onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { apiDrillScenarios, apiStartDrill, apiDrillHistory } from '@/api/fault'
import type { DrillScenario, DrillHistory } from '@/types'

const router = useRouter()
const loading = ref(true)
const scenarios = ref<DrillScenario[]>([])
const history = ref<DrillHistory[]>([])
const startingId = ref<number | null>(null)

onMounted(async () => {
  try {
    scenarios.value = await apiDrillScenarios()
    history.value = await apiDrillHistory()
  } finally {
    loading.value = false
  }
})

async function startDrill(s: DrillScenario) {
  startingId.value = s.taskId
  try {
    await apiStartDrill(s.taskId)
    ElMessage.success(`已开始故障演练「${s.title}」`)
    await router.push(`/labs/${s.environmentCode}`)
  } finally {
    startingId.value = null
  }
}

function envTag(code: string) {
  if (code === 'hospital') return 'danger'
  if (code === 'mysql-server') return 'warning'
  if (code === 'java-server') return 'success'
  return 'info'
}

function difficultyLabel(d: string) {
  const map: Record<string, string> = { BEGINNER: '入门', INTERMEDIATE: '进阶', ADVANCED: '高级' }
  return map[d] ?? d
}
</script>

<style scoped>
.loading-wrap {
  padding: 20px 0;
}

.scenario-grid {
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(300px, 1fr));
  gap: 16px;
}

.scenario-card {
  display: flex;
  flex-direction: column;
}

.scenario-card__head {
  display: flex;
  justify-content: space-between;
  margin-bottom: 10px;
}

.scenario-card__title {
  font-size: 16px;
  margin: 0 0 8px;
  color: var(--medops-text);
}

.scenario-card__desc {
  font-size: 13px;
  line-height: 1.6;
  flex: 1;
}

.scenario-card__meta {
  margin: 10px 0;
  display: flex;
  flex-direction: column;
  gap: 4px;
}

.meta-line {
  display: flex;
  justify-content: space-between;
  font-size: 12px;
}

.meta-label {
  color: var(--medops-text-muted);
}

.meta-val {
  color: var(--medops-text);
}

.scenario-card__btn {
  width: 100%;
}

.history-card {
  margin-top: 16px;
}
</style>
