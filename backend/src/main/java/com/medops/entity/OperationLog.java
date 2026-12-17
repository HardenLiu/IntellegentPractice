package com.medops.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/** 操作审计日志。 */
@Data
@TableName("operation_log")
public class OperationLog {
    private Long id;
    private Long userId;
    private String username;
    private String module;
    private String action;
    private String detail;
    private String ip;
    private LocalDateTime createdAt;
}
