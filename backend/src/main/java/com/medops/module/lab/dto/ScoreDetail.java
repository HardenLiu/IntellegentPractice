package com.medops.module.lab.dto;

import java.util.List;

/**
 * 状态驱动评分明细。
 */
public record ScoreDetail(
        int score,
        boolean completed,
        int stateScore,
        int stateTotal,
        int operationScore,
        int operationTotal,
        int diagnosisScore,
        int diagnosisTotal,
        int verifyScore,
        int verifyTotal,
        List<String> unmetConditions,
        String solution) {
}
