package com.medops.module.lab.dto;

import java.time.LocalDateTime;

/**
 * 实验会话视图。
 */
public record SessionResponse(
        long id,
        long environmentId,
        String environmentName,
        Long taskId,
        String taskTitle,
        String status,
        LocalDateTime startedAt,
        LocalDateTime endedAt,
        Integer score) {
}
