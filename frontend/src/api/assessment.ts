import { get } from './request'
import type { AbilityReport } from '@/types'

export function apiAbilityReport() {
  return get<AbilityReport>('/assessment/report')
}
