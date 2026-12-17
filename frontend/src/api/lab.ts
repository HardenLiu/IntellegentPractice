import { get, post } from './request'
import type { LabEnvironment, LabTask, LabSession, LabOperation } from '@/types'

export function apiLabEnvironments() {
  return get<LabEnvironment[]>('/labs/environments')
}

export function apiLabTasks(environmentId: number) {
  return get<LabTask[]>(`/labs/environments/${environmentId}/tasks`)
}

export function apiStartSession(environmentId: number, taskId?: number | null) {
  return post<LabSession>('/labs/sessions', { environmentId, taskId })
}

export function apiActiveSession() {
  return get<LabSession | null>('/labs/sessions/active')
}

export function apiFinishSession(sessionId: number) {
  return post<LabSession>(`/labs/sessions/${sessionId}/finish`)
}

export function apiLabOperations(sessionId: number) {
  return get<LabOperation[]>(`/labs/sessions/${sessionId}/operations`)
}
