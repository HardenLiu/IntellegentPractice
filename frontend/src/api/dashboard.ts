import { get } from './request'
import type { Dashboard } from '@/types'

export function apiDashboard() {
  return get<Dashboard>('/dashboard')
}
