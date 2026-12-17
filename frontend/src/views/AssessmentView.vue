<template>
  <div class="page-container">
    <div class="page-header">
      <h1>学习评估</h1>
      <p>综合实验、考试与故障演练成绩，生成能力雷达与阶段报告。</p>
    </div>

    <div v-if="loading" class="loading-wrap"><el-skeleton :rows="8" animated /></div>

    <template v-else-if="report">
      <div class="medops-card">
        <div class="flex-between">
          <h3 class="medops-card__title"><el-icon><TrendCharts /></el-icon> 综合能力评估</h3>
          <div class="overall">
            <span class="overall__num">{{ report.overall }}</span>
            <span class="text-muted">综合得分</span>
          </div>
        </div>
        <div ref="radarRef" class="radar-chart"></div>
      </div>

      <div class="grid">
        <div class="medops-card">
          <h3 class="medops-card__title"><el-icon><DataLine /></el-icon> 实训数据</h3>
          <div class="stat-list">
            <div class="stat-item">
              <span class="stat-item__label">实验次数</span>
              <span class="stat-item__val">{{ report.labCount }}</span>
            </div>
            <div class="stat-item">
              <span class="stat-item__label">实验平均分</span>
              <span class="stat-item__val text-accent">{{ report.labAvgScore }}</span>
            </div>
            <div class="stat-item">
              <span class="stat-item__label">考试次数</span>
              <span class="stat-item__val">{{ report.examCount }}</span>
            </div>
            <div class="stat-item">
              <span class="stat-item__label">考试平均分</span>
              <span class="stat-item__val text-accent">{{ report.examAvgScore }}</span>
            </div>
          </div>
        </div>

        <div class="medops-card">
          <h3 class="medops-card__title"><el-icon><Opportunity /></el-icon> 提升建议</h3>
          <el-empty v-if="report.suggestions.length === 0" description="暂无建议" :image-size="60" />
          <ul v-else class="suggestion-list">
            <li v-for="(s, i) in report.suggestions" :key="i">{{ s }}</li>
          </ul>
        </div>
      </div>

      <div class="medops-card">
        <h3 class="medops-card__title"><el-icon><Grid /></el-icon> 能力维度明细</h3>
        <el-table :data="report.dimensions" size="small">
          <el-table-column prop="name" label="维度" min-width="120" />
          <el-table-column label="得分" width="260">
            <template #default="{ row }">
              <el-progress :percentage="row.score" :stroke-width="10" :color="scoreColor(row.score)" />
            </template>
          </el-table-column>
        </el-table>
      </div>
    </template>
  </div>
</template>

<script setup lang="ts">
import { onBeforeUnmount, onMounted, ref } from 'vue'
import * as echarts from 'echarts'
import { apiAbilityReport } from '@/api/assessment'
import type { AbilityReport } from '@/types'

const loading = ref(true)
const report = ref<AbilityReport | null>(null)
const radarRef = ref<HTMLElement>()
let chart: echarts.ECharts | null = null

onMounted(async () => {
  try {
    report.value = await apiAbilityReport()
    renderRadar()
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
  if (!radarRef.value || !report.value) return
  chart = echarts.init(radarRef.value)
  const dims = report.value.dimensions
  chart.setOption({
    backgroundColor: 'transparent',
    radar: {
      indicator: dims.map((d) => ({ name: d.name, max: 100 })),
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
            value: dims.map((d) => d.score),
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

function scoreColor(s: number) {
  if (s >= 80) return '#2dd4a8'
  if (s >= 60) return '#f0a54c'
  return '#ef5350'
}
</script>

<style scoped>
.loading-wrap {
  padding: 20px 0;
}

.overall {
  display: flex;
  flex-direction: column;
  align-items: center;
}

.overall__num {
  font-size: 40px;
  font-weight: 700;
  color: var(--medops-accent);
  line-height: 1;
}

.radar-chart {
  height: 360px;
}

.grid {
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: 16px;
  margin: 16px 0;
}

.stat-list {
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: 12px;
}

.stat-item {
  display: flex;
  flex-direction: column;
  gap: 4px;
  padding: 12px;
  border: 1px solid var(--medops-border);
  border-radius: 6px;
}

.stat-item__label {
  font-size: 12px;
  color: var(--medops-text-muted);
}

.stat-item__val {
  font-size: 22px;
  font-weight: 700;
  color: var(--medops-text);
}

.suggestion-list {
  padding-left: 20px;
  color: var(--medops-text-muted);
  line-height: 2;
}

@media (max-width: 1000px) {
  .grid {
    grid-template-columns: 1fr;
  }
}
</style>
