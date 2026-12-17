<template>
  <div class="page-container narrow">
    <div class="coming-soon medops-card">
      <div class="coming-soon__icon">{{ icon }}</div>
      <h1>{{ title }}</h1>
      <el-tag type="warning" effect="plain" size="large">{{ phase }}</el-tag>
      <p class="coming-soon__desc text-muted">{{ description }}</p>
      <div class="coming-soon__features">
        <h3>规划功能</h3>
        <ul>
          <li v-for="f in features" :key="f">{{ f }}</li>
        </ul>
      </div>
      <el-button @click="router.push('/dashboard')">返回学习首页</el-button>
    </div>
  </div>
</template>

<script setup lang="ts">
import { computed } from 'vue'
import { useRoute, useRouter } from 'vue-router'

const route = useRoute()
const router = useRouter()

const title = computed(() => (route.meta.title as string) || '模块')
const phase = computed(() => (route.meta.phase as string) || '规划中')

const contentMap: Record<string, { icon: string; description: string; features: string[] }> = {
  'Linux 实验室': {
    icon: '>_',
    description: '可扩展的模拟 Linux 文件系统、进程表与服务状态，命令执行结果随实验环境状态变化。',
    features: ['命令交互模拟器（pwd/ls/cd/mkdir/rm/ps/top/systemctl 等）', '文件系统与权限模拟', '进程、CPU、内存、磁盘监控模拟', '日志查询与 Shell 基础练习']
  },
  '网络实验室': {
    icon: '⇄',
    description: 'IP 子网计算、DNS/端口/路由/连通性模拟，以及 HTTP/TLS 分析与防火墙规则模拟。',
    features: ['IP 地址与子网计算', 'DNS 解析与端口检测模拟', '路由与连通性检测', '医院网络拓扑图']
  },
  '数据库实验室': {
    icon: '▤',
    description: '基于 MySQL 8 的 SQL 训练、权限、索引、慢 SQL 分析与备份恢复故障模拟。',
    features: ['SQL 基础训练', '用户权限与连接管理', '慢 SQL 分析与索引优化', '备份恢复与故障模拟']
  },
  'Java 应用运维': {
    icon: '☕',
    description: 'JDK 环境、Spring Boot 部署、JVM 内存、GC 日志、Nginx 反向代理与 502/504 诊断。',
    features: ['JVM 内存与 GC 日志分析', 'Java 进程管理', 'Nginx 反向代理', '502/504 故障诊断']
  },
  'Docker 实验室': {
    icon: '⧉',
    description: 'Dockerfile、镜像/容器/网络/数据卷管理与 Compose，容器日志与故障排查。',
    features: ['镜像与容器管理', '网络与数据卷', 'Docker Compose', '容器日志与故障排查']
  },
  '智慧医疗知识中心': {
    icon: '✚',
    description: 'HIS/EMR/LIS/PACS/RIS 等智慧医院信息系统模拟架构与 HL7/DICOM 知识。',
    features: ['医院信息系统（HIS/EMR/LIS/PACS/RIS）', '医疗集成平台', 'HL7/DICOM 数据交换', '等保与数据脱敏']
  },
  '故障模拟中心': {
    icon: '⚠',
    description: '可扩展故障模拟引擎，覆盖 HIS 无法访问、CPU 过高、OOM、MySQL 连接耗尽等 20+ 场景。',
    features: ['20+ 真实故障场景', '监控状态与日志演化', '诊断步骤与恢复条件', '评分规则与复盘报告']
  },
  '监控中心': {
    icon: '▥',
    description: '模拟 CPU、内存、磁盘、网络、服务状态与告警列表，后续接入 Prometheus/Grafana。',
    features: ['模拟监控指标', '告警列表', 'HTTP 响应时间', '预留 Prometheus/Grafana 接入']
  },
  '面试题库': {
    icon: '?',
    description: '分类面试题库与模拟面试模式，根据回答追问并评价专业性与排障思路。',
    features: ['选择题/判断题/简答/场景题', '随机考试与错题回顾', '模拟面试追问', '能力评价']
  },
  '学习评估': {
    icon: '◔',
    description: '记录知识点掌握、任务完成、故障演练与面试成绩，生成能力雷达与阶段报告。',
    features: ['能力雷达图', '平均故障定位时间', '薄弱模块分析', '阶段报告']
  }
}

const info = computed(() => contentMap[title.value] ?? { icon: '◆', description: '该模块正在建设中。', features: [] })
const icon = computed(() => info.value.icon)
const description = computed(() => info.value.description)
const features = computed(() => info.value.features)
</script>

<style scoped>
.narrow {
  max-width: 760px;
}

.coming-soon {
  text-align: center;
  padding: 48px 32px;
  margin-top: 24px;
}

.coming-soon__icon {
  font-size: 48px;
  color: var(--medops-accent);
}

.coming-soon h1 {
  margin: 16px 0 8px;
}

.coming-soon__desc {
  margin: 12px auto 24px;
  max-width: 560px;
  line-height: 1.7;
}

.coming-soon__features {
  text-align: left;
  margin: 0 auto 28px;
  max-width: 480px;
}

.coming-soon__features h3 {
  color: var(--medops-text);
}

.coming-soon__features ul {
  padding-left: 20px;
  color: var(--medops-text-muted);
  line-height: 2;
}
</style>
