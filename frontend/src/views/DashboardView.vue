<template>
  <div class="page-container">
    <div v-if="loading" class="loading-wrap">
      <el-skeleton :rows="8" animated />
    </div>

    <template v-else-if="dashboard">
      <!-- 顶部欢迎 + 总进度 -->
      <div class="welcome medops-card">
        <div>
          <h2 class="welcome__title">你好，{{ dashboard.nickname }} 👋</h2>
          <p class="text-muted">
            总学习进度 {{ dashboard.completedModules }}/{{ dashboard.totalModules }} 个模块
          </p>
        </div>
        <div class="welcome__progress">
          <el-progress
            type="dashboard"
            :percentage="dashboard.overallPercent"
            :width="120"
            :stroke-width="10"
            color="#2dd4a8"
          >
            <span class="welcome__pct">{{ dashboard.overallPercent }}%</span>
          </el-progress>
        </div>
      </div>

      <div class="grid">
        <!-- 能力雷达 -->
        <div class="medops-card">
          <h3 class="medops-card__title">能力雷达</h3>
          <div ref="radarRef" class="radar-chart"></div>
        </div>

        <!-- 医院系统状态 -->
        <div class="medops-card">
          <h3 class="medops-card__title">模拟医院系统状态</h3>
          <div class="system-list">
            <div v-for="s in dashboard.hospitalSystems" :key="s.code" class="system-item">
              <span class="status-dot" :class="s.status === 'RUNNING' ? 'running' : 'stopped'"></span>
              <span class="system-item__name">{{ s.name }}</span>
              <el-tag v-if="s.simulated" size="small" type="info" effect="plain">模拟</el-tag>
              <span class="text-muted mono">{{ s.status }}</span>
            </div>
          </div>
        </div>
      </div>

      <div class="grid">
        <!-- 学习路线进度 -->
        <div class="medops-card">
          <h3 class="medops-card__title">
            学习路线
            <router-link to="/learning-paths" class="title-link">查看全部 →</router-link>
          </h3>
          <div class="path-list">
            <div
              v-for="p in dashboard.paths"
              :key="p.pathId"
              class="path-item"
              @click="router.push(`/learning-paths/${p.pathId}`)"
            >
              <div class="path-item__head">
                <span class="path-item__name">{{ p.pathName }}</span>
                <span class="text-muted mono">{{ p.completedModules }}/{{ p.totalModules }}</span>
              </div>
              <el-progress :percentage="p.progressPercent" :show-text="false" :stroke-width="6" color="#2dd4a8" />
            </div>
          </div>
        </div>

        <!-- 待完成训练 -->
        <div class="medops-card">
          <h3 class="medops-card__title">待完成训练</h3>
          <div v-if="dashboard.pendingModules.length === 0" class="empty-hint text-muted">
            太棒了，所有模块都已完成！
          </div>
          <div v-else class="pending-list">
            <div
              v-for="m in dashboard.pendingModules"
              :key="m.moduleId"
              class="pending-item"
            >
              <div>
                <div class="pending-item__name">{{ m.moduleName }}</div>
                <div class="text-muted">{{ m.pathName }}</div>
              </div>
              <el-button size="small" text type="primary" @click="goModule(m)">去学习</el-button>
            </div>
          </div>
        </div>
      </div>

      <!-- 学习建议 -->
      <div class="medops-card">
        <h3 class="medops-card__title">学习建议</h3>
        <ul class="suggestions">
          <li v-for="(s, i) in dashboard.suggestions" :key="i">{{ s }}</li>
        </ul>
      </div>
    </template>

    <div v-else class="empty-hint">
      <el-empty description="暂无数据" />
    </div>
  </div>
</template>

<script setup lang="ts">
import { onMounted, onBeforeUnmount, ref } from 'vue'
import { useRouter } from 'vue-router'
import * as echarts from 'echarts'
import { apiDashboard } from '@/api/dashboard'
import type { Dashboard, PendingModule } from '@/types'

const router = useRouter()
const loading = ref(true)
const dashboard = ref<Dashboard | null>(null)
const radarRef = ref<HTMLElement>()
let chart: echarts.ECharts | null = null

onMounted(async () => {
  try {
    dashboard.value = await apiDashboard()
    renderRadar()
  } catch {
    // 错误已处理
  } finally {
    loading.value = false
  }
  window.addEventListener('resize', handleResize)
})

onBeforeUnmount(() => {
  window.removeEventListener('resize', handleResize)
  chart?.dispose()
})

function handleResize() {
  chart?.resize()
}

function renderRadar() {
  if (!radarRef.value || !dashboard.value) return
  chart = echarts.init(radarRef.value)
  const abilities = dashboard.value.abilities
  chart.setOption({
    backgroundColor: 'transparent',
    radar: {
      indicator: abilities.map((a) => ({ name: a.dimensionName, max: 100 })),
      radius: '65%',
      axisName: { color: '#8ba3a0', fontSize: 12 },
      splitLine: { lineStyle: { color: '#1f312d' } },
      splitArea: { areaStyle: { color: ['#0d1917', '#101d1b'] } },
      axisLine: { lineStyle: { color: '#1f312d' } }
    },
    series: [
      {
        type: 'radar',
        data: [
          {
            value: abilities.map((a) => a.score),
            name: '能力评分',
            areaStyle: { color: 'rgba(45, 212, 168, 0.25)' },
            lineStyle: { color: '#2dd4a8', width: 2 },
            itemStyle: { color: '#2dd4a8' }
          }
        ]
      }
    ]
  })
}

function goModule(m: PendingModule) {
  // 跳到对应路线详情页（模块 id 用于后续定位）
  const path = dashboard.value?.paths.find((p) => p.code === m.code)
  if (path) router.push(`/learning-paths/${path.pathId}`)
  else router.push('/learning-paths')
}
</script>

<style scoped>
.welcome {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: 16px;
}

.welcome__title {
  margin: 0 0 6px;
}

.welcome__pct {
  color: var(--medops-text);
  font-size: 18px;
  font-weight: 700;
}

.grid {
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: 16px;
  margin-bottom: 16px;
}

.radar-chart {
  height: 280px;
}

.system-list {
  display: flex;
  flex-direction: column;
  gap: 8px;
}

.system-item {
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 8px 10px;
  background: var(--medops-panel-2);
  border-radius: 6px;
}

.system-item__name {
  flex: 1;
}

.path-list {
  display: flex;
  flex-direction: column;
  gap: 14px;
}

.path-item {
  cursor: pointer;
  padding: 8px 10px;
  border-radius: 6px;
  transition: background-color 0.15s;
}

.path-item:hover {
  background: var(--medops-panel-2);
}

.path-item__head {
  display: flex;
  justify-content: space-between;
  margin-bottom: 4px;
  font-size: 13px;
}

.title-link {
  margin-left: auto;
  font-size: 12px;
  font-weight: 400;
}

.pending-list {
  display: flex;
  flex-direction: column;
  gap: 6px;
}

.pending-item {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 10px 12px;
  background: var(--medops-panel-2);
  border-radius: 6px;
}

.pending-item__name {
  font-weight: 600;
}

.suggestions {
  margin: 0;
  padding-left: 18px;
  color: var(--medops-text);
  line-height: 1.9;
}

.loading-wrap,
.empty-hint {
  padding: 40px 0;
}

@media (max-width: 900px) {
  .grid {
    grid-template-columns: 1fr;
  }
}
</style>
