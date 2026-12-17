package com.medops.module.lab.dto;

import java.util.List;

/** 服务器运行状态（供前端资源指标与服务列表展示）。 */
public record ServerStateResponse(
        String environmentName,
        String environmentCode,
        String hostname,
        String ip,
        String os,
        int cpuCount,
        double cpuUsage,
        double memTotalMb,
        double memUsedMb,
        long diskTotalMb,
        long diskUsedMb,
        String currentUser,
        String cwd,
        List<ServiceStateResponse> services,
        List<Integer> listeningPorts) {

    public record ServiceStateResponse(
            String name,
            String description,
            boolean running,
            boolean enabled,
            String health,
            List<Integer> ports) {
    }
}
