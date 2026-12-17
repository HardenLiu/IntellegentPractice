import { get, post } from './request'
import type { DrillScenario, DrillHistory, LabSession } from '@/types'

export function apiDrillScenarios() {
  return get<DrillScenario[]>('/fault-drills/scenarios')
}

export function apiStartDrill(taskId: number) {
  return post<LabSession>('/fault-drills/start', undefined, { taskId })
}

export function apiDrillHistory() {
  return get<DrillHistory[]>('/fault-drills/history')
}
