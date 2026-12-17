package com.medops.module.monitoring;

import java.util.List;

/** 监控总览。 */
public record MonitoringOverview(
        String hostname,
        String ip,
        String os,
        int cpuCount,
        double cpuUsage,
        double memTotalMb,
        double memUsedMb,
        long diskTotalMb,
        long diskUsedMb,
        int activeAlerts,
        boolean simulated,
        List<ServiceInfo> services) {

    public record ServiceInfo(String name, String description, boolean running, String health, List<Integer> ports) {
    }
}
