<template>
  <div class="page-container">
    <div class="page-header">
      <h1>日志中心</h1>
      <p>查询模拟医院服务器各服务（his-service / nginx / mysql 等）产生的日志。</p>
    </div>

    <div class="medops-card">
      <div class="filter-bar">
        <el-select v-model="filters.unit" placeholder="全部来源" clearable style="width: 180px" @change="load(1)">
          <el-option v-for="s in sources" :key="s" :label="s" :value="s" />
        </el-select>
        <el-select v-model="filters.level" placeholder="全部级别" clearable style="width: 140px" @change="load(1)">
          <el-option label="ERROR" value="ERROR" />
          <el-option label="WARN" value="WARN" />
          <el-option label="INFO" value="INFO" />
        </el-select>
        <el-input
          v-model="filters.keyword"
          placeholder="关键字搜索"
          clearable
          style="width: 240px"
          @keyup.enter="load(1)"
          @clear="load(1)"
        >
          <template #prefix><el-icon><Search /></el-icon></template>
        </el-input>
        <el-button type="primary" @click="load(1)">查询</el-button>
      </div>

      <el-table :data="records" size="small" v-loading="loading" :default-sort="{ prop: 'time', order: 'descending' }">
        <el-table-column prop="time" label="时间" width="200">
          <template #default="{ row }"><span class="mono">{{ row.time }}</span></template>
        </el-table-column>
        <el-table-column prop="unit" label="来源" width="150">
          <template #default="{ row }"><el-tag size="small" effect="plain">{{ row.unit }}</el-tag></template>
        </el-table-column>
        <el-table-column prop="level" label="级别" width="90">
          <template #default="{ row }">
            <el-tag :type="levelTag(row.level)" size="small">{{ row.level }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="message" label="内容" min-width="360">
          <template #default="{ row }"><span class="mono log-msg">{{ row.message }}</span></template>
        </el-table-column>
      </el-table>

      <div class="pager">
        <el-pagination
          v-model:current-page="page"
          :page-size="size"
          :total="total"
          layout="total, prev, pager, next"
          @current-change="load"
        />
      </div>
    </div>
  </div>
</template>

<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import { apiLogs, apiLogSources } from '@/api/log'
import type { LogEntry } from '@/types'

const loading = ref(false)
const records = ref<LogEntry[]>([])
const sources = ref<string[]>([])
const total = ref(0)
const page = ref(1)
const size = 50
const filters = reactive({ unit: '', level: '', keyword: '' })

onMounted(async () => {
  sources.value = await apiLogSources()
  await load(1)
})

async function load(p: number) {
  page.value = p
  loading.value = true
  try {
    const res = await apiLogs({
      unit: filters.unit || undefined,
      level: filters.level || undefined,
      keyword: filters.keyword || undefined,
      page: p,
      size
    })
    records.value = res.records
    total.value = res.total
  } finally {
    loading.value = false
  }
}

function levelTag(l: string) {
  if (l === 'ERROR' || l === 'FATAL') return 'danger'
  if (l === 'WARN') return 'warning'
  if (l === 'INFO') return 'success'
  return 'info'
}
</script>

<style scoped>
.filter-bar {
  display: flex;
  gap: 10px;
  flex-wrap: wrap;
  margin-bottom: 14px;
}

.log-msg {
  font-size: 12px;
  word-break: break-all;
}

.pager {
  display: flex;
  justify-content: flex-end;
  margin-top: 14px;
}
</style>
