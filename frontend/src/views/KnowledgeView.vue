<template>
  <div class="page-container">
    <div class="page-header">
      <h1>知识库</h1>
      <p>运维知识点速查，覆盖 Linux、网络、数据库、Java、Docker 与智慧医疗等领域。</p>
    </div>

    <div class="category-tabs">
      <el-radio-group v-model="category" @change="reload">
        <el-radio-button value="">全部</el-radio-button>
        <el-radio-button v-for="c in categories" :key="c" :value="c">
          {{ categoryLabel(c) }}
        </el-radio-button>
      </el-radio-group>
    </div>

    <div v-if="loading" class="loading-wrap">
      <el-skeleton :rows="6" animated />
    </div>

    <div v-else-if="points.length === 0" class="empty-wrap">
      <el-empty description="该分类下暂无知识点" />
    </div>

    <div v-else class="point-grid">
      <div
        v-for="p in points"
        :key="p.id"
        class="point-card medops-card"
        @click="router.push(`/knowledge/${p.id}`)"
      >
        <h3 class="point-card__title">{{ p.title }}</h3>
        <p class="point-card__desc text-muted">{{ excerpt(p.content) }}</p>
        <div class="point-card__meta">
          <el-tag size="small" effect="plain">{{ categoryLabel(p.category) }}</el-tag>
          <el-tag size="small" effect="plain" type="info">{{ difficultyLabel(p.difficultyLevel) }}</el-tag>
          <span v-if="p.tags" class="text-muted mono">{{ p.tags }}</span>
        </div>
      </div>
    </div>

    <div v-if="total > 0" class="pagination">
      <el-pagination
        background
        layout="prev, pager, next, total"
        :total="total"
        :page-size="size"
        :current-page="page"
        @current-change="onPageChange"
      />
    </div>
  </div>
</template>

<script setup lang="ts">
import { onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import { apiCategories, apiPoints } from '@/api/knowledge'
import type { KnowledgePoint } from '@/types'

const router = useRouter()
const loading = ref(true)
const categories = ref<string[]>([])
const category = ref('')
const points = ref<KnowledgePoint[]>([])
const page = ref(1)
const size = ref(12)
const total = ref(0)

onMounted(async () => {
  try {
    categories.value = await apiCategories()
    await load()
  } finally {
    loading.value = false
  }
})

async function load() {
  loading.value = true
  try {
    const res = await apiPoints({ category: category.value || undefined, page: page.value, size: size.value })
    points.value = res.records
    total.value = res.total
  } finally {
    loading.value = false
  }
}

function reload() {
  page.value = 1
  load()
}

function onPageChange(p: number) {
  page.value = p
  load()
}

function excerpt(content: string) {
  const text = content.replace(/<[^>]+>/g, '').replace(/\s+/g, ' ').trim()
  return text.length > 60 ? text.slice(0, 60) + '…' : text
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
.category-tabs {
  margin-bottom: 16px;
}

.point-grid {
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(320px, 1fr));
  gap: 16px;
}

.point-card {
  cursor: pointer;
  transition: transform 0.15s, border-color 0.15s;
}

.point-card:hover {
  transform: translateY(-3px);
  border-color: var(--medops-accent-dim);
}

.point-card__title {
  margin: 0 0 8px;
  font-size: 16px;
}

.point-card__desc {
  font-size: 13px;
  line-height: 1.6;
  min-height: 42px;
}

.point-card__meta {
  display: flex;
  align-items: center;
  gap: 8px;
  margin-top: 12px;
  font-size: 12px;
}

.pagination {
  margin-top: 20px;
  display: flex;
  justify-content: center;
}

.loading-wrap,
.empty-wrap {
  padding: 40px 0;
}
</style>
