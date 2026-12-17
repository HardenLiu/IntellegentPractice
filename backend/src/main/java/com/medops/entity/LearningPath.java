package com.medops.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;

@Data
@EqualsAndHashCode(callSuper = true)
@TableName("learning_path")
public class LearningPath extends BaseEntity {
    private String name;
    private String code;
    private String description;
    private String category;
    private String difficultyLevel;
    private Integer sortOrder;
    private String icon;
    private Integer estimatedHours;
    private Integer status;
}
