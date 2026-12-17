package com.medops.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.time.LocalDateTime;

@Data
@EqualsAndHashCode(callSuper = true)
@TableName("lab_session")
public class LabSession extends BaseEntity {
    private Long userId;
    private Long environmentId;
    private Long taskId;
    private String status;
    private LocalDateTime startedAt;
    private LocalDateTime endedAt;
    private Integer score;
    private String stateJson;
}
