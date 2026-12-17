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

// 运维工单
export interface Ticket {
  id: number
  ticketNo: string
  title: string
  category: string
  priority: string
  description: string | null
  status: string
  solution: string | null
  creatorId: number
  assigneeId: number | null
  createdAt: string
  updatedAt: string
  resolvedAt: string | null
}

export interface TicketStats {
  total: number
  pending: number
  processing: number
  resolved: number
  byCategory: Record<string, number>
}

// 面试题库
export interface InterviewQuestion {
  id: number
  category: string
  type: string
  question: string
  options: string | null
  answer: string | null
  analysis: string | null
  difficultyLevel: string
  tags: string | null
  createdAt: string | null
  updatedAt: string | null
}

export interface ExamRecord {
  id: number
  userId: number
  examType: string
  totalScore: number
  score: number
  correctCount: number
  totalCount: number
  durationSeconds: number
  startedAt: string
  endedAt: string | null
}

export interface ExamAnswerDetail {
  questionId: number
  question: string
  options: string | null
  userAnswer: string | null
  correctAnswer: string | null
  correct: boolean
  analysis: string | null
}

export interface ExamDetail {
  exam: ExamRecord
  answers: ExamAnswerDetail[]
}

export interface PaperQuestion {
  questionId: number
  type: string
  question: string
  options: string | null
}

export interface UserErrorRecord {
  id: number
  userId: number
  questionId: number
  questionType: string
  wrongAnswer: string | null
  correctAnswer: string | null
  reviewCount: number
  createdAt: string
}

// 学习评估
export interface AbilityDimension {
  dimension: string
  name: string
  score: number
}

export interface AbilityReport {
  overall: number
  dimensions: AbilityDimension[]
  labCount: number
  labAvgScore: number
  examCount: number
  examAvgScore: number
  suggestions: string[]
}

// 监控中心
export interface MonitoringServiceInfo {
  name: string
  description: string
  running: boolean
  health: string
  ports: number[]
}

export interface MonitoringOverview {
  hostname: string
  ip: string
  os: string
  cpuCount: number
  cpuUsage: number
  memTotalMb: number
  memUsedMb: number
  diskTotalMb: number
  diskUsedMb: number
  activeAlerts: number
  simulated: boolean
  services: MonitoringServiceInfo[]
}

export interface MonitoringAlertRule {
  id: number
  name: string
  metric: string
  operator: string
  threshold: number
  severity: string
  target: string | null
  enabled: number
}

export interface MonitoringAlert {
  id: number
  ruleId: number
  metric: string
  target: string | null
  metricValue: number
  message: string
  severity: string
  status: string
  createdAt: string
  resolvedAt: string | null
}

// 日志中心
export interface LogEntry {
  time: string
  unit: string
  level: string
  message: string
}

// 故障演练
export interface DrillScenario {
  environmentId: number
  environmentName: string
  environmentCode: string
  taskId: number
  title: string
  description: string
  objective: string
  background: string | null
  symptom: string | null
  difficultyLevel: string
  score: number
}

export interface DrillHistory {
  sessionId: number
  environmentName: string
  taskTitle: string | null
  status: string
  score: number | null
  startedAt: string
  endedAt: string | null
}

// 后台管理
export interface SysUser {
  id: number
  username: string
  nickname: string
  email: string | null
  avatar: string | null
  role: string
  status: number
  createdAt: string
}

export interface AdminStats {
  userCount: number
  studentCount: number
  adminCount: number
  knowledgeCount: number
  labTaskCount: number
  examCount: number
  ticketCount: number
  activeAlertCount: number
  examsByType: Record<string, number>
}

export interface SimulationScenario {
  id: number
  name: string
  code: string
  category: string
  background: string | null
  businessImpact: string | null
  rootCause: string | null
  diagnosisSteps: string | null
  recoveryCondition: string | null
  scoringRule: string | null
  difficultyLevel: string
  initialState: string | null
  initialLogs: string | null
  createdAt: string | null
  updatedAt: string | null
}

export interface OperationLog {
  id: number
  userId: number | null
  username: string
  module: string
  action: string
  detail: string | null
  createdAt: string
}
