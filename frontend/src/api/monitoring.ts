import { get } from './request'
import type { MonitoringOverview, MonitoringAlertRule, MonitoringAlert } from '@/types'

export function apiMonitoringOverview() {
  return get<MonitoringOverview>('/monitoring/overview')
}

export function apiMonitoringRules() {
  return get<MonitoringAlertRule[]>('/monitoring/rules')
}

export function apiMonitoringAlerts() {
  return get<MonitoringAlert[]>('/monitoring/alerts')
}
