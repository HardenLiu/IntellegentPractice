package com.medops.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;

@Data
@EqualsAndHashCode(callSuper = true)
@TableName("learning_module")
public class LearningModule extends BaseEntity {
    private Long pathId;
    private String name;
    private String code;
    private String description;
    private Integer sortOrder;
    private Integer estimatedMinutes;
}
