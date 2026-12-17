package com.medops.module.learning;

import com.medops.entity.LearningPath;
import lombok.Data;

import java.util.List;

/**
 * 学习路线详情（含模块与进度）。
 */
@Data
public class PathDetailResponse {
    private LearningPath path;
    private List<ModuleWithProgress> modules;
    private int totalModules;
    private int completedModules;
    private int progressPercent;
}
