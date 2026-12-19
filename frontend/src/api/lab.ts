import { get, post } from './request'
import type { LabEnvironment, LabTask, LabSession, LabOperation, ScoreDetail, ServerState, LabSnapshot } from '@/types'

export function apiLabEnvironments() {
  return get<LabEnvironment[]>('/labs/environments')
}

export function apiLabTasks(environmentId: number) {
  return get<LabTask[]>(`/labs/environments/${environmentId}/tasks`)
}

export function apiStartSession(environmentId: number, taskId?: number | null) {
  return post<LabSession>('/labs/sessions', { environmentId, taskId })
}

export function apiActiveSession(environmentId?: number | null) {
  const query = environmentId == null ? '' : `?environmentId=${environmentId}`
  return get<LabSession | null>(`/labs/sessions/active${query}`)
}

export function apiFinishSession(sessionId: number) {
  return post<ScoreDetail>(`/labs/sessions/${sessionId}/finish`)
}

export function apiLabScore(sessionId: number) {
  return get<ScoreDetail>(`/labs/sessions/${sessionId}/score`)
}

export function apiLabReset(sessionId: number) {
  return post<LabSession>(`/labs/sessions/${sessionId}/reset`)
}

export function apiLabServerState(sessionId: number) {
  return get<ServerState>(`/labs/sessions/${sessionId}/state`)
}

export function apiLabOperations(sessionId: number) {
  return get<LabOperation[]>(`/labs/sessions/${sessionId}/operations`)
}

export function apiLabSnapshots(sessionId: number) {
  return get<LabSnapshot[]>(`/labs/sessions/${sessionId}/snapshots`)
}

export function apiLabCreateSnapshot(sessionId: number, name?: string) {
  return post<LabSnapshot>(`/labs/sessions/${sessionId}/snapshots?name=${encodeURIComponent(name || '')}`)
}

export function apiLabRestoreSnapshot(sessionId: number, snapshotId: number) {
  return post<void>(`/labs/sessions/${sessionId}/snapshots/${snapshotId}/restore`)
}
