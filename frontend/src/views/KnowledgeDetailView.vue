<template>
  <div class="page-container narrow">
    <div v-if="loading" class="loading-wrap">
      <el-skeleton :rows="8" animated />
    </div>

    <template v-else-if="point">
      <div class="page-header">
        <el-button text @click="router.back()">
          <el-icon><ArrowLeft /></el-icon> 返回
        </el-button>
        <h1>{{ point.title }}</h1>
        <div class="meta">
          <el-tag size="small" effect="plain">{{ categoryLabel(point.category) }}</el-tag>
          <el-tag size="small" effect="plain" type="info">{{ difficultyLabel(point.difficultyLevel) }}</el-tag>
          <span v-if="point.tags" class="text-muted mono">{{ point.tags }}</span>
        </div>
      </div>

      <div class="content medops-card">
        <!-- eslint-disable-next-line vue/no-v-html -->
        <div class="markdown-body" v-html="html"></div>
      </div>
    </template>

    <div v-else class="empty-wrap">
      <el-empty description="知识点不存在" />
    </div>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { apiPointDetail } from '@/api/knowledge'
import { renderMarkdown } from '@/utils/markdown'
import type { KnowledgePoint } from '@/types'

const route = useRoute()
const router = useRouter()
const loading = ref(true)
const point = ref<KnowledgePoint | null>(null)

const html = computed(() => (point.value ? renderMarkdown(point.value.content) : ''))

onMounted(async () => {
  try {
    point.value = await apiPointDetail(Number(route.params.id))
  } finally {
    loading.value = false
  }
})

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
.narrow {
  max-width: 900px;
}

.meta {
  display: flex;
  align-items: center;
  gap: 8px;
}

.content {
  line-height: 1.8;
}

.markdown-body :deep(h2),
.markdown-body :deep(h3),
.markdown-body :deep(h4) {
  margin-top: 20px;
  margin-bottom: 10px;
  color: var(--medops-accent);
}

.markdown-body :deep(.code-block) {
  background: #0a100f;
  border: 1px solid var(--medops-border);
  border-radius: 6px;
  padding: 12px 16px;
  overflow-x: auto;
  font-size: 13px;
  line-height: 1.6;
}

.markdown-body :deep(.inline-code) {
  background: #0a100f;
  border: 1px solid var(--medops-border);
  border-radius: 4px;
  padding: 1px 6px;
  color: var(--medops-accent);
  font-size: 13px;
}

.markdown-body :deep(ul),
.markdown-body :deep(ol) {
  padding-left: 22px;
}

.markdown-body :deep(li) {
  margin: 4px 0;
}

.loading-wrap,
.empty-wrap {
  padding: 40px 0;
}
</style>
