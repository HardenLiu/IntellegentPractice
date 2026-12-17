// 后端统一响应结构
export interface ApiResult<T = unknown> {
  code: number
  message: string
  data: T
}

export interface PageResult<T> {
  records: T[]
  total: number
  current: number
  size: number
}

// 认证
export interface UserInfo {
  id: number
  username: string
  nickname: string
  email: string | null
  avatar: string | null
  role: string
}

export interface LoginResponse {
  token: string
  tokenType: string
  user: UserInfo
}

// 学习路线
export interface LearningPath {
  id: number
  name: string
  code: string
  description: string
  category: string
  difficultyLevel: string
  sortOrder: number
  icon: string
  estimatedHours: number
  status: number
}

export interface LearningModule {
  id: number
  pathId: number
  name: string
  code: string
  description: string
  sortOrder: number
  estimatedMinutes: number
}

export interface ModuleWithProgress {
  module: LearningModule
  knowledgePointCount: number
  completedKnowledgePointCount: number
  status: string
  progressPercent: number
}

export interface PathDetail {
  path: LearningPath
  modules: ModuleWithProgress[]
  totalModules: number
  completedModules: number
  progressPercent: number
}

export interface PathProgress {
  pathId: number
  pathName: string
  code: string
  category: string
  icon: string
  totalModules: number
  completedModules: number
  progressPercent: number
}

// 知识点
export interface KnowledgePoint {
  id: number
  moduleId: number
  title: string
  content: string
  category: string
  difficultyLevel: string
  tags: string
  sortOrder: number
}

// 首页聚合
export interface AbilityScore {
  dimension: string
  dimensionName: string
  score: number
}

export interface PendingModule {
  moduleId: number
  moduleName: string
  pathName: string
  code: string
}

export interface HospitalSystem {
  code: string
  name: string
  status: string
  simulated: boolean
}

export interface Dashboard {
  userId: number
  nickname: string
  role: string
  totalModules: number
  completedModules: number
  overallPercent: number
  paths: PathProgress[]
  abilities: AbilityScore[]
  pendingModules: PendingModule[]
  hospitalSystems: HospitalSystem[]
  suggestions: string[]
}

// 实验室
export interface LabEnvironment {
  id: number
  name: string
  code: string
  type: string
  description: string
  hostname: string | null
  ip: string | null
  os: string | null
  cpu: number | null
  memoryMb: number | null
  diskMb: number | null
  taskCount: number
}

export interface LabTask {
  id: number
  environmentId: number
  title: string
  description: string
  objective: string
  background: string | null
  symptom: string | null
  hints: string | null
  score: number
  difficultyLevel: string
  sortOrder: number
}

export interface LabSession {
  id: number
  environmentId: number
  environmentName: string | null
  taskId: number | null
  taskTitle: string | null
  status: string
  startedAt: string
  endedAt: string | null
  score: number | null
}

export interface LabOperation {
  id: number
  command: string
  output: string
  exitCode: number
  isCorrect: number
  createdAt: string
}

export interface ScoreDetail {
  score: number
  completed: boolean
  stateScore: number
  stateTotal: number
  operationScore: number
  operationTotal: number
  diagnosisScore: number
  diagnosisTotal: number
  verifyScore: number
  verifyTotal: number
  unmetConditions: string[]
  solution: string | null
}

export interface ServiceState {
  name: string
  description: string
  running: boolean
  enabled: boolean
  health: string
  ports: number[]
}

export interface ServerState {
  environmentName: string
  environmentCode: string
  hostname: string
  ip: string
  os: string
  cpuCount: number
  cpuUsage: number
  memTotalMb: number
  memUsedMb: number
  diskTotalMb: number
  diskUsedMb: number
  currentUser: string
  cwd: string
  services: ServiceState[]
  listeningPorts: number[]
}

export interface LabSnapshot {
  id: number
  name: string
  createdAt: string
}
