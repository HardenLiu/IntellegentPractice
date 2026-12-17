import { get, post } from './request'
import type { PageResult, InterviewQuestion, ExamRecord, ExamDetail, UserErrorRecord, PaperQuestion } from '@/types'

export function apiInterviewQuestions(params?: { category?: string; type?: string; page?: number; size?: number }) {
  return get<PageResult<InterviewQuestion>>('/interview/questions', params)
}

export function apiStartExam(category?: string, count?: number) {
  return post<ExamRecord>('/interview/exams/start', undefined, { category, count })
}

export function apiExamPaper(examRecordId: number) {
  return get<PaperQuestion[]>(`/interview/exams/${examRecordId}/paper`)
}

export function apiSubmitExam(examRecordId: number, answers: { questionId: number; answer: string }[]) {
  return post<ExamDetail>(`/interview/exams/${examRecordId}/submit`, { answers })
}

export function apiMyExams() {
  return get<ExamRecord[]>('/interview/exams')
}

export function apiExamDetail(examRecordId: number) {
  return get<ExamDetail>(`/interview/exams/${examRecordId}`)
}

export function apiErrorBook() {
  return get<UserErrorRecord[]>('/interview/errors')
}
