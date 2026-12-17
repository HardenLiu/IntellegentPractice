package com.medops.module.dashboard;

import lombok.AllArgsConstructor;
import lombok.Data;

/**
 * 待完成模块。
 */
@Data
@AllArgsConstructor
public class PendingModule {
    private Long moduleId;
    private String moduleName;
    private String pathName;
    private String code;
}
