package com.medops.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/** 监控告警记录。 */
@Data
@TableName("monitoring_alert")
public class MonitoringAlert {
    private Long id;
    private Long ruleId;
    private String metric;
    private String target;
    private Double metricValue;
    private String message;
    private String severity;
    private String status;
    private LocalDateTime createdAt;
    private LocalDateTime resolvedAt;
}
