package com.medops.module.fault;

import java.time.LocalDateTime;

/** 演练历史记录。 */
public record DrillHistory(
        Long sessionId,
        String environmentName,
        String taskTitle,
        String status,
        Integer score,
        LocalDateTime startedAt,
        LocalDateTime endedAt) {
}
