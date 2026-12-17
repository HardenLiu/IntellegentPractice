package com.medops.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("lab_snapshot")
public class LabSnapshot {
    private Long id;
    private Long sessionId;
    private Long userId;
    private String name;
    private String stateJson;
    private LocalDateTime createdAt;
}
