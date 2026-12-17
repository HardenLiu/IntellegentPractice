package com.medops.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;

/** 监控告警规则。 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("monitoring_alert_rule")
public class MonitoringAlertRule extends BaseEntity {
    private String name;
    private String metric;
    private String operator;
    private Double threshold;
    private String severity;
    private String target;
    private Integer enabled;
}
