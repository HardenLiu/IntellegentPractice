package com.medops.module.dashboard;

import lombok.AllArgsConstructor;
import lombok.Data;

/**
 * 能力维度评分（雷达图）。
 */
@Data
@AllArgsConstructor
public class AbilityScore {
    private String dimension;
    private String dimensionName;
    private int score;
}
