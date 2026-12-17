import { get } from './request'
import type { KnowledgePoint, PageResult } from '@/types'

export function apiCategories() {
  return get<string[]>('/knowledge/categories')
}

export function apiPoints(params: { moduleId?: number; category?: string; page?: number; size?: number }) {
  return get<PageResult<KnowledgePoint>>('/knowledge/points', params as Record<string, unknown>)
}

export function apiPointDetail(id: number) {
  return get<KnowledgePoint>(`/knowledge/points/${id}`)
}

export function apiPointsByModule(moduleId: number) {
  return get<KnowledgePoint[]>(`/knowledge/modules/${moduleId}/points`)
}
