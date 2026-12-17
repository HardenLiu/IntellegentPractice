package com.medops.module.learning;

import lombok.Data;

/**
 * 单条学习路线进度概览。
 */
@Data
public class PathProgress {
    private Long pathId;
    private String pathName;
    private String code;
    private String category;
    private String icon;
    private int totalModules;
    private int completedModules;
    private int progressPercent;
}
