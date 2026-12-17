package com.medops.module.learning;

import com.medops.entity.LearningModule;
import lombok.Data;

/**
 * 模块 + 进度 视图对象。
 */
@Data
public class ModuleWithProgress {
    private LearningModule module;
    private int knowledgePointCount;
    private int completedKnowledgePointCount;
    private String status;
    private int progressPercent;
}
