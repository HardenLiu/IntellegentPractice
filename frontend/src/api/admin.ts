import { get, post, put, del } from './request'
import type { PageResult, SysUser, AdminStats, SimulationScenario, MonitoringAlertRule, OperationLog, KnowledgePoint, InterviewQuestion } from '@/types'

export function apiAdminStats() {
  return get<AdminStats>('/admin/stats')
}

export function apiAdminUsers(params?: { page?: number; size?: number; role?: string }) {
  return get<PageResult<SysUser>>('/admin/users', params)
}

export function apiUpdateUser(id: number, data: { status?: number; role?: string }) {
  return put<SysUser>(`/admin/users/${id}`, data)
}

export function apiSaveKnowledge(data: KnowledgePoint) {
  return post<KnowledgePoint>('/admin/knowledge', data)
}

export function apiDeleteKnowledge(id: number) {
  return del<void>(`/admin/knowledge/${id}`)
}

export function apiSaveQuestion(data: InterviewQuestion) {
  return post<InterviewQuestion>('/admin/questions', data)
}

export function apiDeleteQuestion(id: number) {
  return del<void>(`/admin/questions/${id}`)
}

export function apiAdminScenarios() {
  return get<SimulationScenario[]>('/admin/scenarios')
}

export function apiSaveScenario(data: SimulationScenario) {
  return post<SimulationScenario>('/admin/scenarios', data)
}

export function apiDeleteScenario(id: number) {
  return del<void>(`/admin/scenarios/${id}`)
}

export function apiAdminRules() {
  return get<MonitoringAlertRule[]>('/admin/rules')
}

export function apiSaveRule(data: MonitoringAlertRule) {
  return post<MonitoringAlertRule>('/admin/rules', data)
}

export function apiDeleteRule(id: number) {
  return del<void>(`/admin/rules/${id}`)
}

export function apiAuditLogs(params?: { page?: number; size?: number; module?: string }) {
  return get<PageResult<OperationLog>>('/admin/audit-logs', params)
}
