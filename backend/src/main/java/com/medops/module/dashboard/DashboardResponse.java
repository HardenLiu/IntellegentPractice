package com.medops.module.dashboard;

import com.medops.module.learning.PathProgress;
import lombok.Data;

import java.util.List;

/**
 * 学习首页聚合数据。
 */
@Data
public class DashboardResponse {
    private Long userId;
    private String nickname;
    private String role;
    private int totalModules;
    private int completedModules;
    private int overallPercent;
    private List<PathProgress> paths;
    private List<AbilityScore> abilities;
    private List<PendingModule> pendingModules;
    private List<HospitalSystem> hospitalSystems;
    private List<String> suggestions;
}
