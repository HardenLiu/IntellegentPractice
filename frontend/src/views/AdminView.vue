<template>
  <div class="page-container">
    <div class="page-header">
      <h1>后台管理</h1>
      <p>平台统计、用户管理、故障场景、告警规则与审计日志。</p>
    </div>

    <el-tabs v-model="activeTab">
      <!-- 平台统计 -->
      <el-tab-pane label="平台统计" name="stats">
        <div v-if="stats" class="stats-grid">
          <div v-for="s in statCards" :key="s.label" class="medops-card stat-card">
            <div class="stat-card__num text-accent">{{ s.value }}</div>
            <div class="stat-card__label text-muted">{{ s.label }}</div>
          </div>
        </div>
      </el-tab-pane>

      <!-- 用户管理 -->
      <el-tab-pane label="用户管理" name="users">
        <div class="medops-card">
          <el-table :data="users" size="small">
            <el-table-column prop="id" label="ID" width="60" />
            <el-table-column prop="username" label="用户名" width="140" />
            <el-table-column prop="nickname" label="昵称" width="140" />
            <el-table-column prop="email" label="邮箱" min-width="160" />
            <el-table-column prop="role" label="角色" width="100">
              <template #default="{ row }">
                <el-tag :type="row.role === 'ADMIN' ? 'danger' : 'info'" size="small">{{ row.role }}</el-tag>
              </template>
            </el-table-column>
            <el-table-column prop="status" label="状态" width="90">
              <template #default="{ row }">
                <el-tag :type="row.status === 1 ? 'success' : 'warning'" size="small">{{ row.status === 1 ? '正常' : '禁用' }}</el-tag>
              </template>
            </el-table-column>
            <el-table-column prop="createdAt" label="注册时间" width="180" />
            <el-table-column label="操作" width="120" fixed="right">
              <template #default="{ row }">
                <el-button size="small" type="primary" text @click="openUserEdit(row)">编辑</el-button>
              </template>
            </el-table-column>
          </el-table>
          <div class="pager">
            <el-pagination v-model:current-page="userPage" :page-size="userSize" :total="userTotal" layout="total, prev, pager, next" @current-change="loadUsers" />
          </div>
        </div>
      </el-tab-pane>

      <!-- 故障场景 -->
      <el-tab-pane label="故障场景" name="scenarios">
        <div class="medops-card">
          <div class="flex-between" style="margin-bottom: 12px">
            <span class="text-muted">共 {{ scenarios.length }} 个场景</span>
            <el-button type="primary" size="small" @click="openScenarioEdit(null)"><el-icon><Plus /></el-icon> 新增场景</el-button>
          </div>
          <el-table :data="scenarios" size="small">
            <el-table-column prop="id" label="ID" width="60" />
            <el-table-column prop="name" label="名称" width="160" />
            <el-table-column prop="code" label="编码" width="150">
              <template #default="{ row }"><span class="mono">{{ row.code }}</span></template>
            </el-table-column>
            <el-table-column prop="category" label="分类" width="110" />
            <el-table-column prop="difficultyLevel" label="难度" width="90" />
            <el-table-column prop="rootCause" label="根因" min-width="180" show-overflow-tooltip />
            <el-table-column label="操作" width="140" fixed="right">
              <template #default="{ row }">
                <el-button size="small" type="primary" text @click="openScenarioEdit(row)">编辑</el-button>
                <el-button size="small" type="danger" text @click="deleteScenario(row)">删除</el-button>
              </template>
            </el-table-column>
          </el-table>
        </div>
      </el-tab-pane>

      <!-- 告警规则 -->
      <el-tab-pane label="告警规则" name="rules">
        <div class="medops-card">
          <div class="flex-between" style="margin-bottom: 12px">
            <span class="text-muted">共 {{ rules.length }} 条规则</span>
            <el-button type="primary" size="small" @click="openRuleEdit(null)"><el-icon><Plus /></el-icon> 新增规则</el-button>
          </div>
          <el-table :data="rules" size="small">
            <el-table-column prop="id" label="ID" width="60" />
            <el-table-column prop="name" label="名称" width="160" />
            <el-table-column label="条件" min-width="160">
              <template #default="{ row }"><span class="mono">{{ row.metric }} {{ row.operator }} {{ row.threshold }}</span></template>
            </el-table-column>
            <el-table-column prop="severity" label="级别" width="100">
              <template #default="{ row }"><el-tag :type="severityTag(row.severity)" size="small">{{ row.severity }}</el-tag></template>
            </el-table-column>
            <el-table-column prop="target" label="目标" width="120">
              <template #default="{ row }">{{ row.target || '—' }}</template>
            </el-table-column>
            <el-table-column prop="enabled" label="状态" width="90">
              <template #default="{ row }">{{ row.enabled === 1 ? '启用' : '停用' }}</template>
            </el-table-column>
            <el-table-column label="操作" width="140" fixed="right">
              <template #default="{ row }">
                <el-button size="small" type="primary" text @click="openRuleEdit(row)">编辑</el-button>
                <el-button size="small" type="danger" text @click="deleteRule(row)">删除</el-button>
              </template>
            </el-table-column>
          </el-table>
        </div>
      </el-tab-pane>

      <!-- 审计日志 -->
      <el-tab-pane label="审计日志" name="audit">
        <div class="medops-card">
          <el-table :data="logs" size="small">
            <el-table-column prop="id" label="ID" width="70" />
            <el-table-column prop="username" label="操作人" width="120" />
            <el-table-column prop="module" label="模块" width="110" />
            <el-table-column prop="action" label="动作" width="120" />
            <el-table-column prop="detail" label="详情" min-width="220" show-overflow-tooltip />
            <el-table-column prop="createdAt" label="时间" width="180" />
          </el-table>
          <div class="pager">
            <el-pagination v-model:current-page="logPage" :page-size="logSize" :total="logTotal" layout="total, prev, pager, next" @current-change="loadLogs" />
          </div>
        </div>
      </el-tab-pane>
    </el-tabs>

    <!-- 用户编辑 -->
    <el-dialog v-model="showUserEdit" title="编辑用户" width="420px">
      <el-form label-width="80px">
        <el-form-item label="用户名"><el-input :model-value="userEdit?.username" disabled /></el-form-item>
        <el-form-item label="角色">
          <el-select v-model="userEditForm.role" style="width: 100%">
            <el-option label="学员 STUDENT" value="STUDENT" />
            <el-option label="管理员 ADMIN" value="ADMIN" />
          </el-select>
        </el-form-item>
        <el-form-item label="状态">
          <el-select v-model="userEditForm.status" style="width: 100%">
            <el-option label="正常" :value="1" />
            <el-option label="禁用" :value="0" />
          </el-select>
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="showUserEdit = false">取消</el-button>
        <el-button type="primary" @click="saveUser">保存</el-button>
      </template>
    </el-dialog>

    <!-- 场景编辑 -->
    <el-dialog v-model="showScenarioEdit" title="故障场景" width="620px">
      <el-form :model="scenarioForm" label-width="90px">
        <el-form-item label="名称"><el-input v-model="scenarioForm.name" /></el-form-item>
        <el-form-item label="编码"><el-input v-model="scenarioForm.code" /></el-form-item>
        <el-form-item label="分类">
          <el-select v-model="scenarioForm.category" style="width: 100%">
            <el-option v-for="c in ['APPLICATION', 'DATABASE', 'NETWORK', 'RESOURCE', 'PERFORMANCE', 'CONTAINER']" :key="c" :label="c" :value="c" />
          </el-select>
        </el-form-item>
        <el-form-item label="难度">
          <el-select v-model="scenarioForm.difficultyLevel" style="width: 100%">
            <el-option label="入门" value="BEGINNER" />
            <el-option label="进阶" value="INTERMEDIATE" />
            <el-option label="高级" value="ADVANCED" />
          </el-select>
        </el-form-item>
        <el-form-item label="背景"><el-input v-model="scenarioForm.background" type="textarea" :rows="2" /></el-form-item>
        <el-form-item label="业务影响"><el-input v-model="scenarioForm.businessImpact" type="textarea" :rows="2" /></el-form-item>
        <el-form-item label="根因"><el-input v-model="scenarioForm.rootCause" type="textarea" :rows="2" /></el-form-item>
        <el-form-item label="诊断步骤"><el-input v-model="scenarioForm.diagnosisSteps" type="textarea" :rows="2" /></el-form-item>
        <el-form-item label="恢复条件"><el-input v-model="scenarioForm.recoveryCondition" type="textarea" :rows="2" /></el-form-item>
        <el-form-item label="初始状态"><el-input v-model="scenarioForm.initialState" type="textarea" :rows="2" placeholder="JSON 数组，如 [{op: stop_service, name: his-service}]" /></el-form-item>
        <el-form-item label="初始日志"><el-input v-model="scenarioForm.initialLogs" type="textarea" :rows="2" /></el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="showScenarioEdit = false">取消</el-button>
        <el-button type="primary" @click="saveScenario">保存</el-button>
      </template>
    </el-dialog>

    <!-- 规则编辑 -->
    <el-dialog v-model="showRuleEdit" title="告警规则" width="480px">
      <el-form :model="ruleForm" label-width="80px">
        <el-form-item label="名称"><el-input v-model="ruleForm.name" /></el-form-item>
        <el-form-item label="指标"><el-input v-model="ruleForm.metric" placeholder="如 cpu_usage" /></el-form-item>
        <el-form-item label="运算符">
          <el-select v-model="ruleForm.operator" style="width: 100%">
            <el-option v-for="o in ['>', '>=', '<', '<=', '==']" :key="o" :label="o" :value="o" />
          </el-select>
        </el-form-item>
        <el-form-item label="阈值"><el-input-number v-model="ruleForm.threshold" :min="0" style="width: 100%" /></el-form-item>
        <el-form-item label="级别">
          <el-select v-model="ruleForm.severity" style="width: 100%">
            <el-option label="CRITICAL" value="CRITICAL" />
            <el-option label="WARNING" value="WARNING" />
            <el-option label="INFO" value="INFO" />
          </el-select>
        </el-form-item>
        <el-form-item label="目标"><el-input v-model="ruleForm.target" placeholder="可选，如 his-service" /></el-form-item>
        <el-form-item label="启用">
          <el-switch v-model="ruleForm.enabled" :active-value="1" :inactive-value="0" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="showRuleEdit = false">取消</el-button>
        <el-button type="primary" @click="saveRule">保存</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import {
  apiAdminStats, apiAdminUsers, apiUpdateUser, apiAdminScenarios, apiSaveScenario, apiDeleteScenario,
  apiAdminRules, apiSaveRule, apiDeleteRule, apiAuditLogs
} from '@/api/admin'
import type { AdminStats, SysUser, SimulationScenario, MonitoringAlertRule, OperationLog } from '@/types'

const activeTab = ref('stats')

// 统计
const stats = ref<AdminStats | null>(null)
const statCards = computed(() => {
  const s = stats.value
  if (!s) return []
  return [
    { label: '用户总数', value: s.userCount },
    { label: '学员数', value: s.studentCount },
    { label: '管理员数', value: s.adminCount },
    { label: '知识点', value: s.knowledgeCount },
    { label: '实验任务', value: s.labTaskCount },
    { label: '考试次数', value: s.examCount },
    { label: '工单数', value: s.ticketCount },
    { label: '活动告警', value: s.activeAlertCount }
  ]
})

// 用户
const users = ref<SysUser[]>([])
const userPage = ref(1)
const userSize = 10
const userTotal = ref(0)
const showUserEdit = ref(false)
const userEdit = ref<SysUser | null>(null)
const userEditForm = reactive({ role: 'STUDENT', status: 1 })

// 场景
const scenarios = ref<SimulationScenario[]>([])
const showScenarioEdit = ref(false)
const scenarioForm = reactive<Record<string, unknown>>({})

// 规则
const rules = ref<MonitoringAlertRule[]>([])
const showRuleEdit = ref(false)
const ruleForm = reactive<Record<string, unknown>>({})

// 日志
const logs = ref<OperationLog[]>([])
const logPage = ref(1)
const logSize = 20
const logTotal = ref(0)

onMounted(async () => {
  stats.value = await apiAdminStats()
  await loadUsers(1)
  scenarios.value = await apiAdminScenarios()
  rules.value = await apiAdminRules()
  await loadLogs(1)
})

async function loadUsers(p: number) {
  userPage.value = p
  const res = await apiAdminUsers({ page: p, size: userSize })
  users.value = res.records
  userTotal.value = res.total
}

function openUserEdit(u: SysUser) {
  userEdit.value = u
  userEditForm.role = u.role
  userEditForm.status = u.status
  showUserEdit.value = true
}

async function saveUser() {
  if (!userEdit.value) return
  await apiUpdateUser(userEdit.value.id, { ...userEditForm })
  ElMessage.success('已保存')
  showUserEdit.value = false
  await loadUsers(userPage.value)
}

function openScenarioEdit(s: SimulationScenario | null) {
  Object.keys(scenarioForm).forEach((k) => delete scenarioForm[k])
  if (s) {
    Object.assign(scenarioForm, {
      id: s.id, name: s.name, code: s.code, category: s.category, difficultyLevel: s.difficultyLevel,
      background: s.background, businessImpact: s.businessImpact, rootCause: s.rootCause,
      diagnosisSteps: s.diagnosisSteps, recoveryCondition: s.recoveryCondition,
      initialState: s.initialState, initialLogs: s.initialLogs
    })
  } else {
    Object.assign(scenarioForm, { category: 'APPLICATION', difficultyLevel: 'INTERMEDIATE' })
  }
  showScenarioEdit.value = true
}

async function saveScenario() {
  await apiSaveScenario(scenarioForm as unknown as SimulationScenario)
  ElMessage.success('已保存')
  showScenarioEdit.value = false
  scenarios.value = await apiAdminScenarios()
}

async function deleteScenario(s: SimulationScenario) {
  await ElMessageBox.confirm(`确认删除场景「${s.name}」？`, '提示', { type: 'warning' })
  await apiDeleteScenario(s.id)
  ElMessage.success('已删除')
  scenarios.value = await apiAdminScenarios()
}

function openRuleEdit(r: MonitoringAlertRule | null) {
  Object.keys(ruleForm).forEach((k) => delete ruleForm[k])
  if (r) {
    Object.assign(ruleForm, {
      id: r.id, name: r.name, metric: r.metric, operator: r.operator,
      threshold: r.threshold, severity: r.severity, target: r.target, enabled: r.enabled
    })
  } else {
    Object.assign(ruleForm, { operator: '>', threshold: 80, severity: 'WARNING', enabled: 1 })
  }
  showRuleEdit.value = true
}

async function saveRule() {
  await apiSaveRule(ruleForm as unknown as MonitoringAlertRule)
  ElMessage.success('已保存')
  showRuleEdit.value = false
  rules.value = await apiAdminRules()
}

async function deleteRule(r: MonitoringAlertRule) {
  await ElMessageBox.confirm(`确认删除规则「${r.name}」？`, '提示', { type: 'warning' })
  await apiDeleteRule(r.id)
  ElMessage.success('已删除')
  rules.value = await apiAdminRules()
}

async function loadLogs(p: number) {
  logPage.value = p
  const res = await apiAuditLogs({ page: p, size: logSize })
  logs.value = res.records
  logTotal.value = res.total
}

function severityTag(s: string) {
  if (s === 'CRITICAL') return 'danger'
  if (s === 'WARNING') return 'warning'
  return 'info'
}
</script>

<style scoped>
.stats-grid {
  display: grid;
  grid-template-columns: repeat(4, 1fr);
  gap: 14px;
}

.stat-card {
  text-align: center;
}

.stat-card__num {
  font-size: 30px;
  font-weight: 700;
  line-height: 1.2;
}

.stat-card__label {
  font-size: 12px;
}

.pager {
  display: flex;
  justify-content: flex-end;
  margin-top: 14px;
}

@media (max-width: 900px) {
  .stats-grid {
    grid-template-columns: repeat(2, 1fr);
  }
}
</style>
