package com.medops.module.lab.dto;

import java.time.LocalDateTime;

/**
 * 实验操作记录视图。
 */
public record OperationResponse(
        long id,
        String command,
        String output,
        int exitCode,
        int isCorrect,
        LocalDateTime createdAt) {
}
