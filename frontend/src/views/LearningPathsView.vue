<template>
  <div class="page-container">
    <div class="page-header">
      <h1>学习路线</h1>
      <p>按照系统化的学习路线，从 Linux 基础到医疗信息化运维，逐步进阶。</p>
    </div>

    <div v-if="loading" class="loading-wrap">
      <el-skeleton :rows="6" animated />
    </div>

    <div v-else-if="paths.length === 0" class="empty-wrap">
      <el-empty description="暂无学习路线" />
    </div>

    <div v-else class="path-grid">
      <div
        v-for="p in paths"
        :key="p.id"
        class="path-card medops-card"
        @click="router.push(`/learning-paths/${p.id}`)"
      >
        <div class="path-card__head">
          <span class="path-card__icon">{{ iconOf(p.icon) }}</span>
          <el-tag size="small" effect="plain">{{ difficultyLabel(p.difficultyLevel) }}</el-tag>
        </div>
        <h3 class="path-card__title">{{ p.name }}</h3>
        <p class="path-card__desc text-muted">{{ p.description }}</p>
        <div class="path-card__meta">
          <span class="text-muted">约 {{ p.estimatedHours }} 小时</span>
          <span class="text-muted">{{ categoryLabel(p.category) }}</span>
        </div>
        <div class="path-card__progress">
          <el-progress :percentage="progressOf(p.id)" :show-text="true" :stroke-width="6" color="#2dd4a8" />
        </div>
      </div>
    </div>
  </div>
</template>

<script setup lang="ts">
import { onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import { apiLearningPaths } from '@/api/learning'
import { apiLearningProgress } from '@/api/learning'
import type { LearningPath, PathProgress } from '@/types'

const router = useRouter()
const loading = ref(true)
const paths = ref<LearningPath[]>([])
const progressMap = ref<Record<number, number>>({})

onMounted(async () => {
  try {
    paths.value = await apiLearningPaths()
    try {
      const progress = await apiLearningProgress()
      progressMap.value = Object.fromEntries(
        progress.map((p: PathProgress) => [p.pathId, p.progressPercent])
      )
    } catch {
      // 未登录或无进度时忽略
    }
  } finally {
    loading.value = false
  }
})

function progressOf(id: number) {
  return progressMap.value[id] ?? 0
}

function iconOf(icon: string | undefined) {
  const map: Record<string, string> = {
    terminal: '>_',
    network: '⇄',
    database: '▤',
    java: '☕',
    docker: '⧉',
    hospital: '✚',
    shield: '⛨'
  }
  return map[icon ?? ''] ?? '◆'
}

function categoryLabel(c: string) {
  const map: Record<string, string> = {
    LINUX: 'Linux',
    NETWORK: '网络',
    DATABASE: '数据库',
    JAVA: 'Java',
    DOCKER: 'Docker',
    MEDICAL: '智慧医疗',
    SECURITY: '安全运维'
  }
  return map[c] ?? c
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
.path-grid {
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(300px, 1fr));
  gap: 16px;
}

.path-card {
  cursor: pointer;
  transition: transform 0.15s, border-color 0.15s;
  display: flex;
  flex-direction: column;
}

.path-card:hover {
  transform: translateY(-3px);
  border-color: var(--medops-accent-dim);
}

.path-card__head {
  display: flex;
  justify-content: space-between;
  align-items: center;
}

.path-card__icon {
  font-size: 26px;
  color: var(--medops-accent);
}

.path-card__title {
  margin: 12px 0 8px;
  font-size: 17px;
}

.path-card__desc {
  font-size: 13px;
  line-height: 1.6;
  flex: 1;
  min-height: 42px;
}

.path-card__meta {
  display: flex;
  justify-content: space-between;
  font-size: 12px;
  margin: 12px 0;
}

.loading-wrap,
.empty-wrap {
  padding: 40px 0;
}
</style>
