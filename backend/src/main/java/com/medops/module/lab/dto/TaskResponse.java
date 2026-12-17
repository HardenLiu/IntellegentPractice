package com.medops.module.lab.dto;

/**
 * 实验任务视图（不暴露 expected_commands 参考答案）。
 */
public record TaskResponse(
        long id,
        long environmentId,
        String title,
        String description,
        String objective,
        String background,
        String symptom,
        String hints,
        int score,
        String difficultyLevel,
        int sortOrder) {
}
