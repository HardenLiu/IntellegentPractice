import { get } from './request'
import type { PageResult, LogEntry } from '@/types'

export function apiLogs(params?: { unit?: string; keyword?: string; level?: string; page?: number; size?: number }) {
  return get<PageResult<LogEntry>>('/logs', params)
}

export function apiLogSources() {
  return get<string[]>('/logs/sources')
}
