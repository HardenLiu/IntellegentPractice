<template>
  <div class="page-container">
    <div class="page-header">
      <h1>智慧医疗知识中心</h1>
      <p>了解 HIS / EMR / LIS / PACS / RIS 等医院信息系统架构与 HL7 / DICOM 数据交换标准。</p>
    </div>

    <!-- 医院系统状态 -->
    <div class="medops-card">
      <h3 class="medops-card__title"><el-icon><FirstAidKit /></el-icon> 模拟医院信息系统</h3>
      <div v-if="loading" class="text-muted">加载中...</div>
      <div v-else class="system-grid">
        <div v-for="s in hospitalSystems" :key="s.code" class="system-card">
          <span class="status-dot" :class="s.status === 'RUNNING' ? 'running' : 'stopped'"></span>
          <div class="system-card__body">
            <div class="system-card__name">{{ s.name }}</div>
            <div class="text-muted mono">{{ s.code }}</div>
          </div>
          <el-tag v-if="s.simulated" size="small" type="info" effect="plain">模拟</el-tag>
        </div>
      </div>
      <p class="text-muted hint">系统状态来自你的实验会话模拟结果，可在各实验室与故障演练中实际改变。</p>
    </div>

    <!-- 知识卡片 -->
    <div class="grid">
      <div v-for="k in knowledge" :key="k.title" class="medops-card knowledge-card">
        <div class="knowledge-card__icon">{{ k.icon }}</div>
        <h3 class="knowledge-card__title">{{ k.title }}</h3>
        <p class="text-muted knowledge-card__desc">{{ k.desc }}</p>
        <ul class="knowledge-card__points">
          <li v-for="p in k.points" :key="p">{{ p }}</li>
        </ul>
      </div>
    </div>

    <!-- 相关入口 -->
    <div class="medops-card">
      <h3 class="medops-card__title"><el-icon><Link /></el-icon> 相关实训</h3>
      <div class="entry-list">
        <el-button @click="router.push('/fault-sim')"><el-icon><WarningFilled /></el-icon> 故障模拟中心</el-button>
        <el-button @click="router.push('/labs/mysql-server')"><el-icon><Coin /></el-icon> 数据库实验室</el-button>
        <el-button @click="router.push('/monitoring')"><el-icon><DataLine /></el-icon> 监控中心</el-button>
      </div>
    </div>
  </div>
</template>

<script setup lang="ts">
import { onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import { apiDashboard } from '@/api/dashboard'
import type { HospitalSystem } from '@/types'

const router = useRouter()
const loading = ref(true)
const hospitalSystems = ref<HospitalSystem[]>([])

const knowledge = [
  {
    icon: '🏥',
    title: 'HIS 医院信息系统',
    desc: '覆盖门诊、住院、药房、收费等核心业务流程的医院综合管理系统。',
    points: ['门诊挂号与收费', '住院医嘱与病历', '药房发药管理']
  },
  {
    icon: '📋',
    title: 'EMR 电子病历',
    desc: '结构化的患者诊疗记录，实现病历电子化与临床数据共享。',
    points: ['结构化病历模板', '临床决策支持', '病历质控']
  },
  {
    icon: '🧪',
    title: 'LIS 检验系统',
    desc: '连接检验设备与 HIS，管理标本、检验结果与报告。',
    points: ['标本条码管理', '检验结果自动上报', '危急值提醒']
  },
  {
    icon: '🩻',
    title: 'PACS/RIS 影像系统',
    desc: '医学影像（CT/MR/DR）的采集、存储、传输与阅片。',
    points: ['DICOM 影像标准', '影像存储与调阅', '放射科工作流']
  },
  {
    icon: '🔗',
    title: '医疗集成平台',
    desc: '通过 HL7 等标准实现各系统间数据交换与互操作。',
    points: ['HL7 消息交换', '集成引擎与路由', '患者主索引 MPI']
  },
  {
    icon: '🔐',
    title: '等保与数据安全',
    desc: '医疗数据安全与隐私保护，满足等保与脱敏要求。',
    points: ['等保 2.0 三级', '数据脱敏与审计', '访问控制与日志']
  }
]

onMounted(async () => {
  try {
    const d = await apiDashboard()
    hospitalSystems.value = d.hospitalSystems
  } finally {
    loading.value = false
  }
})
</script>

<style scoped>
.system-grid {
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(220px, 1fr));
  gap: 12px;
}

.system-card {
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 12px;
  border: 1px solid var(--medops-border);
  border-radius: 6px;
  background: var(--medops-panel-2);
}

.system-card__body {
  flex: 1;
}

.system-card__name {
  font-weight: 600;
  font-size: 14px;
}

.hint {
  margin-top: 12px;
  font-size: 12px;
}

.grid {
  display: grid;
  grid-template-columns: repeat(3, 1fr);
  gap: 16px;
  margin: 16px 0;
}

.knowledge-card {
  display: flex;
  flex-direction: column;
}

.knowledge-card__icon {
  font-size: 28px;
}

.knowledge-card__title {
  font-size: 15px;
  margin: 8px 0 4px;
  color: var(--medops-text);
}

.knowledge-card__desc {
  font-size: 13px;
  line-height: 1.6;
}

.knowledge-card__points {
  margin: 8px 0 0;
  padding-left: 18px;
  font-size: 12px;
  color: var(--medops-text-muted);
  line-height: 1.8;
}

.entry-list {
  display: flex;
  gap: 12px;
  flex-wrap: wrap;
}

@media (max-width: 1000px) {
  .grid {
    grid-template-columns: 1fr;
  }
}
</style>
