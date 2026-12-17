import { get, post, put } from './request'
import type { PageResult, Ticket, TicketStats, SysUser } from '@/types'

export function apiTickets(params?: { category?: string; status?: string; page?: number; size?: number }) {
  return get<PageResult<Ticket>>('/tickets', params)
}

export function apiTicket(id: number) {
  return get<Ticket>(`/tickets/${id}`)
}

export function apiCreateTicket(data: Record<string, unknown>) {
  return post<Ticket>('/tickets', data)
}

export function apiUpdateTicket(id: number, data: Record<string, unknown>) {
  return put<Ticket>(`/tickets/${id}`, data)
}

export function apiTicketStats() {
  return get<TicketStats>('/tickets/stats')
}

export function apiAssignees() {
  return get<SysUser[]>('/tickets/assignees')
}
