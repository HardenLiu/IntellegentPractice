package com.medops.module.monitoring;

import com.medops.common.result.Result;
import com.medops.common.security.SecurityUtils;
import com.medops.entity.MonitoringAlert;
import com.medops.entity.MonitoringAlertRule;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 监控中心接口。
 */
@RestController
@RequestMapping("/api/monitoring")
@RequiredArgsConstructor
public class MonitoringController {

    private final MonitoringService monitoringService;

    @GetMapping("/overview")
    public Result<MonitoringOverview> overview() {
        return Result.success(monitoringService.overview(SecurityUtils.getCurrentUserId()));
    }

    @GetMapping("/rules")
    public Result<List<MonitoringAlertRule>> rules() {
        return Result.success(monitoringService.rules());
    }

    @GetMapping("/alerts")
    public Result<List<MonitoringAlert>> alerts() {
        return Result.success(monitoringService.alerts(SecurityUtils.getCurrentUserId()));
    }
}
