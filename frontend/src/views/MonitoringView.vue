<template>
  <div class="page-container">
    <div class="page-header">
      <h1>监控中心</h1>
      <p>模拟医院服务器集群的 CPU / 内存 / 磁盘 / 服务状态与告警列表。</p>
    </div>

    <div v-if="loading" class="loading-wrap"><el-skeleton :rows="6" animated /></div>

    <template v-else-if="overview">
      <!-- 服务器概览 -->
      <div class="medops-card">
        <div class="flex-between">
          <h3 class="medops-card__title">
            <el-icon><Monitor /></el-icon> {{ overview.hostname }}
          </h3>
          <el-tag v-if="overview.simulated" type="info" effect="plain">模拟数据</el-tag>
        </div>
        <div class="meta text-muted mono">{{ overview.ip }} · {{ overview.os }} · {{ overview.cpuCount }} 核</div>
        <div class="metric-row">
          <div class="metric">
            <span class="metric__label">CPU</span>
            <el-progress :percentage="Math.round(overview.cpuUsage)" :stroke-width="10" :color="usageColor(overview.cpuUsage)" />
            <span class="metric__value">{{ overview.cpuUsage.toFixed(1) }}%</span>
          </div>
          <div class="metric">
            <span class="metric__label">内存</span>
            <el-progress :percentage="memPercent" :stroke-width="10" :color="usageColor(memPercent)" />
            <span class="metric__value">{{ fmtMb(overview.memUsedMb) }} / {{ fmtMb(overview.memTotalMb) }}</span>
          </div>
          <div class="metric">
            <span class="metric__label">磁盘</span>
            <el-progress :percentage="diskPercent" :stroke-width="10" :color="usageColor(diskPercent)" />
            <span class="metric__value">{{ fmtMb(overview.diskUsedMb) }} / {{ fmtMb(overview.diskTotalMb) }}</span>
          </div>
        </div>
        <div class="service-list">
          <div v-for="s in overview.services" :key="s.name" class="service-item">
            <span class="status-dot" :class="s.running ? 'running' : 'stopped'"></span>
            <span class="mono">{{ s.name }}</span>
            <el-tag v-if="s.health && s.health !== 'healthy'" size="small" type="warning" effect="plain">{{ s.health }}</el-tag>
            <span class="text-muted">{{ s.ports.length ? '端口 ' + s.ports.join(', ') : '' }}</span>
          </div>
        </div>
      </div>

      <div class="grid">
        <!-- 告警列表 -->
        <div class="medops-card">
          <h3 class="medops-card__title">
            <el-icon><WarningFilled /></el-icon> 活动告警（{{ overview.activeAlerts }}）
          </h3>
          <el-empty v-if="alerts.length === 0" description="暂无告警" :image-size="60" />
          <div v-else class="alert-list">
            <div v-for="a in alerts" :key="a.id" class="alert-item">
              <el-tag :type="severityTag(a.severity)" size="small" effect="dark">{{ a.severity }}</el-tag>
              <div class="alert-item__body">
                <div class="alert-item__msg">{{ a.message }}</div>
                <div class="text-muted mono">{{ a.metric }}={{ a.metricValue }} · {{ a.createdAt }}</div>
              </div>
            </div>
          </div>
        </div>

        <!-- 告警规则 -->
        <div class="medops-card">
          <h3 class="medops-card__title">
            <el-icon><SetUp /></el-icon> 告警规则
          </h3>
          <el-table :data="rules" size="small" :show-header="true">
            <el-table-column prop="name" label="规则" min-width="120" />
            <el-table-column label="条件" min-width="150">
              <template #default="{ row }">
                <span class="mono">{{ row.metric }} {{ row.operator }} {{ row.threshold }}</span>
              </template>
            </el-table-column>
            <el-table-column prop="severity" label="级别" width="80">
              <template #default="{ row }">
                <el-tag :type="severityTag(row.severity)" size="small" effect="plain">{{ row.severity }}</el-tag>
              </template>
            </el-table-column>
            <el-table-column label="状态" width="80">
              <template #default="{ row }">
                <el-tag :type="row.enabled === 1 ? 'success' : 'info'" size="small">{{ row.enabled === 1 ? '启用' : '停用' }}</el-tag>
              </template>
            </el-table-column>
          </el-table>
        </div>
      </div>
    </template>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { apiMonitoringOverview, apiMonitoringRules, apiMonitoringAlerts } from '@/api/monitoring'
import type { MonitoringOverview, MonitoringAlertRule, MonitoringAlert } from '@/types'

const loading = ref(true)
const overview = ref<MonitoringOverview | null>(null)
const rules = ref<MonitoringAlertRule[]>([])
const alerts = ref<MonitoringAlert[]>([])

const memPercent = computed(() => {
  const o = overview.value
  if (!o || !o.memTotalMb) return 0
  return Math.round((o.memUsedMb / o.memTotalMb) * 100)
})

const diskPercent = computed(() => {
  const o = overview.value
  if (!o || !o.diskTotalMb) return 0
  return Math.round((o.diskUsedMb / o.diskTotalMb) * 100)
})

onMounted(async () => {
  try {
    const [o, r, a] = await Promise.all([apiMonitoringOverview(), apiMonitoringRules(), apiMonitoringAlerts()])
    overview.value = o
    rules.value = r
    alerts.value = a
  } finally {
    loading.value = false
  }
})

function severityTag(s: string) {
  if (s === 'CRITICAL') return 'danger'
  if (s === 'WARNING') return 'warning'
  return 'info'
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
.loading-wrap {
  padding: 20px 0;
}

.meta {
  margin-bottom: 14px;
  font-size: 12px;
}

.metric-row {
  display: grid;
  grid-template-columns: repeat(3, 1fr);
  gap: 16px;
  margin-bottom: 14px;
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
  padding-top: 12px;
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

.grid {
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: 16px;
  margin-top: 16px;
}

.alert-list {
  display: flex;
  flex-direction: column;
  gap: 10px;
}

.alert-item {
  display: flex;
  gap: 10px;
  align-items: flex-start;
}

.alert-item__body {
  flex: 1;
}

.alert-item__msg {
  font-size: 13px;
  color: var(--medops-text);
}

@media (max-width: 1000px) {
  .grid {
    grid-template-columns: 1fr;
  }

  .metric-row {
    grid-template-columns: 1fr;
  }
}
</style>
