import { get, post } from './request'
import type { LoginResponse, UserInfo } from '@/types'

export interface RegisterPayload {
  username: string
  password: string
  nickname?: string
  email?: string
}

export function apiLogin(username: string, password: string) {
  return post<LoginResponse>('/auth/login', { username, password })
}

export function apiRegister(payload: RegisterPayload) {
  return post<UserInfo>('/auth/register', payload)
}

export function apiMe() {
  return get<UserInfo>('/auth/me')
}
