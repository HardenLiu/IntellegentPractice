<template>
  <div class="page-container">
    <div v-if="loading" class="loading-wrap">
      <el-skeleton :rows="8" animated />
    </div>

    <template v-else-if="detail">
      <div class="page-header">
        <el-button text @click="router.back()">
          <el-icon><ArrowLeft /></el-icon> 返回
        </el-button>
        <h1>{{ detail.path.name }}</h1>
        <p>{{ detail.path.description }}</p>
      </div>

      <div class="progress-bar medops-card">
        <div class="flex-between">
          <span>路线进度：{{ detail.completedModules }}/{{ detail.totalModules }} 个模块</span>
          <span class="text-accent mono">{{ detail.progressPercent }}%</span>
        </div>
        <el-progress :percentage="detail.progressPercent" :stroke-width="8" color="#2dd4a8" />
      </div>

      <el-collapse v-model="activeModules" class="module-collapse">
        <el-collapse-item v-for="m in detail.modules" :key="m.module.id" :name="m.module.id">
          <template #title>
            <div class="module-title">
              <span class="module-title__idx">{{ m.module.sortOrder }}</span>
              <span class="module-title__name">{{ m.module.name }}</span>
              <el-tag
                size="small"
                effect="plain"
                :type="statusType(m.status)"
              >
                {{ statusLabel(m.status) }}
              </el-tag>
              <span class="text-muted mono">{{ m.completedKnowledgePointCount }}/{{ m.knowledgePointCount }} 知识点</span>
            </div>
          </template>

          <div class="module-body">
            <p class="text-muted">{{ m.module.description }}</p>
            <div class="module-body__actions">
              <el-button size="small" type="primary" plain @click="completeModule(m)">
                标记整个模块完成
              </el-button>
            </div>
            <div v-if="pointsMap[m.module.id]" class="point-list">
              <div
                v-for="pt in pointsMap[m.module.id]"
                :key="pt.id"
                class="point-item"
              >
                <div class="point-item__main">
                  <router-link :to="`/knowledge/${pt.id}`" class="point-item__title">{{ pt.title }}</router-link>
                  <span class="text-muted mono">{{ pt.difficultyLevel }}</span>
                </div>
                <el-button size="small" text type="primary" @click="completePoint(pt)">标记完成</el-button>
              </div>
            </div>
            <div v-else class="text-muted empty-hint">本模块暂无知识点</div>
          </div>
        </el-collapse-item>
      </el-collapse>
    </template>

    <div v-else class="empty-wrap">
      <el-empty description="路线不存在" />
    </div>
  </div>
</template>

<script setup lang="ts">
import { onMounted, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { apiPathDetail, apiCompleteModule, apiCompleteKnowledgePoint } from '@/api/learning'
import { apiPointsByModule as fetchPoints } from '@/api/knowledge'
import type { PathDetail, ModuleWithProgress, KnowledgePoint } from '@/types'

const route = useRoute()
const router = useRouter()
const loading = ref(true)
const detail = ref<PathDetail | null>(null)
const activeModules = ref<number[]>([])
const pointsMap = ref<Record<number, KnowledgePoint[]>>({})

onMounted(async () => {
  const id = Number(route.params.id)
  try {
    detail.value = await apiPathDetail(id)
    activeModules.value = [detail.value.modules[0]?.module.id].filter(Boolean)
    await loadPoints()
  } finally {
    loading.value = false
  }
})

async function loadPoints() {
  if (!detail.value) return
  await Promise.all(
    detail.value.modules.map(async (m) => {
      const points = await fetchPoints(m.module.id)
      pointsMap.value[m.module.id] = points
    })
  )
}

function statusType(s: string) {
  if (s === 'COMPLETED') return 'success'
  if (s === 'IN_PROGRESS') return 'warning'
  return 'info'
}

function statusLabel(s: string) {
  const map: Record<string, string> = {
    COMPLETED: '已完成',
    IN_PROGRESS: '进行中',
    NOT_STARTED: '未开始'
  }
  return map[s] ?? s
}

async function completeModule(m: ModuleWithProgress) {
  await apiCompleteModule(m.module.id)
  ElMessage.success(`已完成模块「${m.module.name}」`)
  await refresh()
}

async function completePoint(pt: KnowledgePoint) {
  await apiCompleteKnowledgePoint(pt.id)
  ElMessage.success(`已完成知识点「${pt.title}」`)
  await refresh()
}

async function refresh() {
  const id = Number(route.params.id)
  detail.value = await apiPathDetail(id)
}
</script>

<style scoped>
.progress-bar {
  margin-bottom: 16px;
}

.module-collapse {
  border: none;
}

.module-collapse :deep(.el-collapse-item__header) {
  background: var(--medops-panel);
  border: 1px solid var(--medops-border);
  border-radius: 8px;
  padding: 0 16px;
  height: 56px;
  margin-bottom: 8px;
}

.module-collapse :deep(.el-collapse-item__wrap) {
  border: none;
  background: transparent;
}

.module-collapse :deep(.el-collapse-item__content) {
  background: var(--medops-panel);
  border: 1px solid var(--medops-border);
  border-radius: 8px;
  margin-bottom: 8px;
}

.module-title {
  display: flex;
  align-items: center;
  gap: 12px;
  width: 100%;
}

.module-title__idx {
  width: 24px;
  height: 24px;
  border-radius: 50%;
  background: var(--medops-accent-dim);
  color: #04110d;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  font-weight: 700;
  font-size: 13px;
}

.module-title__name {
  font-weight: 600;
}

.module-body {
  padding: 8px 0;
}

.module-body__actions {
  margin-bottom: 12px;
}

.point-list {
  display: flex;
  flex-direction: column;
  gap: 4px;
}

.point-item {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 10px 12px;
  background: var(--medops-panel-2);
  border-radius: 6px;
}

.point-item__main {
  display: flex;
  align-items: center;
  gap: 10px;
}

.point-item__title {
  color: var(--medops-text);
  font-weight: 500;
}

.point-item__title:hover {
  color: var(--medops-accent);
}

.loading-wrap,
.empty-wrap {
  padding: 40px 0;
}

.empty-hint {
  padding: 12px 0;
}
</style>
