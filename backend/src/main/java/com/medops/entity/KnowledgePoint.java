package com.medops.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;

@Data
@EqualsAndHashCode(callSuper = true)
@TableName("knowledge_point")
public class KnowledgePoint extends BaseEntity {
    private Long moduleId;
    private String title;
    private String content;
    private String category;
    private String difficultyLevel;
    private String tags;
    private Integer sortOrder;
}
