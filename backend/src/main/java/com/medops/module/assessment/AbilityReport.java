package com.medops.module.assessment;

import java.util.List;

/** 能力评估报告。 */
public record AbilityReport(
        int overall,
        List<AbilityDimension> dimensions,
        int labCount,
        int labAvgScore,
        int examCount,
        int examAvgScore,
        List<String> suggestions) {
}
