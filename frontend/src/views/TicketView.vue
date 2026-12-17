<template>
  <div class="page-container">
    <div class="page-header">
      <h1>运维工单</h1>
      <p>报障与处理流程：学员提交故障工单，管理员跟进处理并给出解决方案。</p>
    </div>

    <!-- 统计 -->
    <div class="stats-grid">
      <div class="medops-card stat-card">
        <div class="stat-card__num">{{ stats?.total ?? 0 }}</div>
        <div class="stat-card__label text-muted">全部工单</div>
      </div>
      <div class="medops-card stat-card">
        <div class="stat-card__num text-warning">{{ stats?.pending ?? 0 }}</div>
        <div class="stat-card__label text-muted">待处理</div>
      </div>
      <div class="medops-card stat-card">
        <div class="stat-card__num">{{ stats?.processing ?? 0 }}</div>
        <div class="stat-card__label text-muted">处理中</div>
      </div>
      <div class="medops-card stat-card">
        <div class="stat-card__num text-accent">{{ stats?.resolved ?? 0 }}</div>
        <div class="stat-card__label text-muted">已解决</div>
      </div>
    </div>

    <div class="medops-card">
      <div class="filter-bar">
        <el-select v-model="filters.category" placeholder="全部分类" clearable style="width: 140px" @change="load(1)">
          <el-option v-for="c in categories" :key="c" :label="c" :value="c" />
        </el-select>
        <el-select v-model="filters.status" placeholder="全部状态" clearable style="width: 140px" @change="load(1)">
          <el-option v-for="s in statuses" :key="s.value" :label="s.label" :value="s.value" />
        </el-select>
        <el-button type="primary" @click="showCreate = true"><el-icon><Plus /></el-icon> 新建工单</el-button>
      </div>

      <el-table :data="tickets" v-loading="loading" size="small" @row-click="openDetail">
        <el-table-column prop="ticketNo" label="工单号" width="170">
          <template #default="{ row }"><span class="mono">{{ row.ticketNo }}</span></template>
        </el-table-column>
        <el-table-column prop="title" label="标题" min-width="200" show-overflow-tooltip />
        <el-table-column prop="category" label="分类" width="90">
          <template #default="{ row }"><el-tag size="small" effect="plain">{{ row.category }}</el-tag></template>
        </el-table-column>
        <el-table-column prop="priority" label="优先级" width="90">
          <template #default="{ row }"><el-tag :type="priorityTag(row.priority)" size="small">{{ priorityLabel(row.priority) }}</el-tag></template>
        </el-table-column>
        <el-table-column prop="status" label="状态" width="100">
          <template #default="{ row }"><el-tag :type="statusTag(row.status)" size="small">{{ statusLabel(row.status) }}</el-tag></template>
        </el-table-column>
        <el-table-column prop="createdAt" label="创建时间" width="180" />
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

    <!-- 新建工单 -->
    <el-dialog v-model="showCreate" title="新建工单" width="520px">
      <el-form :model="createForm" label-width="80px">
        <el-form-item label="标题" required>
          <el-input v-model="createForm.title" placeholder="简要描述故障/需求" />
        </el-form-item>
        <el-form-item label="分类">
          <el-select v-model="createForm.category" style="width: 100%">
            <el-option v-for="c in categories" :key="c" :label="c" :value="c" />
          </el-select>
        </el-form-item>
        <el-form-item label="优先级">
          <el-select v-model="createForm.priority" style="width: 100%">
            <el-option v-for="p in priorities" :key="p.value" :label="p.label" :value="p.value" />
          </el-select>
        </el-form-item>
        <el-form-item label="描述">
          <el-input v-model="createForm.description" type="textarea" :rows="4" placeholder="故障现象、影响范围等" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="showCreate = false">取消</el-button>
        <el-button type="primary" :loading="creating" @click="createTicket">提交</el-button>
      </template>
    </el-dialog>

    <!-- 工单详情 / 处理 -->
    <el-dialog v-model="showDetail" title="工单详情" width="560px">
      <div v-if="current" class="detail">
        <div class="detail__head">
          <span class="mono">{{ current.ticketNo }}</span>
          <el-tag :type="statusTag(current.status)" size="small">{{ statusLabel(current.status) }}</el-tag>
        </div>
        <h3 class="detail__title">{{ current.title }}</h3>
        <div class="detail__meta text-muted">
          <span>分类：{{ current.category }}</span>
          <span>优先级：{{ priorityLabel(current.priority) }}</span>
          <span>创建：{{ current.createdAt }}</span>
        </div>
        <div class="detail__block">
          <div class="detail__label">问题描述</div>
          <p class="detail__text">{{ current.description || '—' }}</p>
        </div>

        <template v-if="isAdmin">
          <div class="detail__block">
            <div class="detail__label">状态更新</div>
            <el-select v-model="updateForm.status" style="width: 100%">
              <el-option v-for="s in statuses" :key="s.value" :label="s.label" :value="s.value" />
            </el-select>
          </div>
          <div class="detail__block">
            <div class="detail__label">解决方案</div>
            <el-input v-model="updateForm.solution" type="textarea" :rows="4" placeholder="填写解决方案" />
          </div>
        </template>
        <div v-else class="detail__block">
          <div class="detail__label">解决方案</div>
          <p class="detail__text">{{ current.solution || '待处理' }}</p>
        </div>
      </div>
      <template #footer>
        <el-button @click="showDetail = false">关闭</el-button>
        <el-button v-if="isAdmin" type="primary" :loading="updating" @click="updateTicket">保存</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { apiTickets, apiTicketStats, apiCreateTicket, apiUpdateTicket } from '@/api/ticket'
import { useUserStore } from '@/stores/user'
import type { Ticket, TicketStats } from '@/types'

const userStore = useUserStore()
const isAdmin = computed(() => userStore.user?.role === 'ADMIN')

const categories = ['故障', '需求', '咨询', '其他']
const priorities = [
  { value: 'LOW', label: '低' },
  { value: 'MEDIUM', label: '中' },
  { value: 'HIGH', label: '高' },
  { value: 'URGENT', label: '紧急' }
]
const statuses = [
  { value: 'PENDING', label: '待处理' },
  { value: 'ASSIGNED', label: '已派单' },
  { value: 'PROCESSING', label: '处理中' },
  { value: 'RESOLVED', label: '已解决' },
  { value: 'CLOSED', label: '已关闭' }
]

const loading = ref(false)
const tickets = ref<Ticket[]>([])
const stats = ref<TicketStats | null>(null)
const total = ref(0)
const page = ref(1)
const size = 10
const filters = reactive({ category: '', status: '' })

const showCreate = ref(false)
const creating = ref(false)
const createForm = reactive({ title: '', category: '故障', priority: 'MEDIUM', description: '' })

const showDetail = ref(false)
const current = ref<Ticket | null>(null)
const updating = ref(false)
const updateForm = reactive({ status: '', solution: '' })

onMounted(async () => {
  await Promise.all([load(1), loadStats()])
})

async function load(p: number) {
  page.value = p
  loading.value = true
  try {
    const res = await apiTickets({
      category: filters.category || undefined,
      status: filters.status || undefined,
      page: p,
      size
    })
    tickets.value = res.records
    total.value = res.total
  } finally {
    loading.value = false
  }
}

async function loadStats() {
  stats.value = await apiTicketStats()
}

async function createTicket() {
  if (!createForm.title.trim()) {
    ElMessage.warning('请填写工单标题')
    return
  }
  creating.value = true
  try {
    await apiCreateTicket({ ...createForm })
    ElMessage.success('工单已提交')
    showCreate.value = false
    createForm.title = ''
    createForm.description = ''
    await Promise.all([load(1), loadStats()])
  } finally {
    creating.value = false
  }
}

async function openDetail(row: Ticket) {
  current.value = row
  updateForm.status = row.status
  updateForm.solution = row.solution || ''
  showDetail.value = true
}

async function updateTicket() {
  if (!current.value) return
  updating.value = true
  try {
    await apiUpdateTicket(current.value.id, {
      status: updateForm.status,
      solution: updateForm.solution
    })
    ElMessage.success('已保存')
    showDetail.value = false
    await Promise.all([load(page.value), loadStats()])
  } finally {
    updating.value = false
  }
}

function priorityLabel(p: string) {
  return priorities.find((x) => x.value === p)?.label ?? p
}

function priorityTag(p: string) {
  if (p === 'URGENT' || p === 'HIGH') return 'danger'
  if (p === 'MEDIUM') return 'warning'
  return 'info'
}

function statusLabel(s: string) {
  return statuses.find((x) => x.value === s)?.label ?? s
}

function statusTag(s: string) {
  if (s === 'RESOLVED' || s === 'CLOSED') return 'success'
  if (s === 'PROCESSING' || s === 'ASSIGNED') return 'warning'
  return 'info'
}
</script>

<style scoped>
.stats-grid {
  display: grid;
  grid-template-columns: repeat(4, 1fr);
  gap: 14px;
  margin-bottom: 16px;
}

.stat-card {
  text-align: center;
}

.stat-card__num {
  font-size: 30px;
  font-weight: 700;
  color: var(--medops-text);
  line-height: 1.2;
}

.stat-card__label {
  font-size: 12px;
}

.filter-bar {
  display: flex;
  gap: 12px;
  align-items: center;
  margin-bottom: 14px;
}

.pager {
  display: flex;
  justify-content: flex-end;
  margin-top: 14px;
}

.detail__head {
  display: flex;
  justify-content: space-between;
  align-items: center;
  margin-bottom: 8px;
}

.detail__title {
  margin: 0 0 8px;
  font-size: 17px;
  color: var(--medops-text);
}

.detail__meta {
  display: flex;
  gap: 16px;
  font-size: 12px;
  margin-bottom: 14px;
}

.detail__block {
  margin-bottom: 14px;
}

.detail__label {
  font-size: 12px;
  font-weight: 600;
  color: var(--medops-accent);
  margin-bottom: 4px;
}

.detail__text {
  margin: 0;
  font-size: 13px;
  line-height: 1.6;
  color: var(--medops-text);
  white-space: pre-wrap;
}

@media (max-width: 900px) {
  .stats-grid {
    grid-template-columns: repeat(2, 1fr);
  }
}
</style>
