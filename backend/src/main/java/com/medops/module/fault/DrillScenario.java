package com.medops.module.fault;

/** 故障演练场景卡片。 */
public record DrillScenario(
        Long environmentId,
        String environmentName,
        String environmentCode,
        Long taskId,
        String title,
        String description,
        String objective,
        String background,
        String symptom,
        String difficultyLevel,
        int score) {
}
