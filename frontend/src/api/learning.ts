import { get, post } from './request'
import type { LearningPath, PathDetail, PathProgress } from '@/types'

export function apiLearningPaths() {
  return get<LearningPath[]>('/learning-paths')
}

export function apiPathDetail(id: number) {
  return get<PathDetail>(`/learning-paths/${id}`)
}

export function apiLearningProgress() {
  return get<PathProgress[]>('/learning-progress')
}

export function apiCompleteModule(moduleId: number) {
  return post<void>(`/learning-progress/modules/${moduleId}/complete`)
}

export function apiCompleteKnowledgePoint(pointId: number) {
  return post<void>(`/learning-progress/knowledge/${pointId}/complete`)
}
