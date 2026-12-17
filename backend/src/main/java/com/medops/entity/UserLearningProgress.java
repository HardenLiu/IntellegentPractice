package com.medops.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.time.LocalDateTime;

@Data
@EqualsAndHashCode(callSuper = true)
@TableName("user_learning_progress")
public class UserLearningProgress extends BaseEntity {
    private Long userId;
    private Long pathId;
    private Long moduleId;
    private Long knowledgePointId;
    private String status;
    private Integer progressPercent;
    private LocalDateTime lastLearnedAt;
    private LocalDateTime completedAt;
}
