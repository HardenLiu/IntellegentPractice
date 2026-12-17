package com.medops.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("lab_operation_record")
public class LabOperationRecord {
    private Long id;
    private Long sessionId;
    private Long userId;
    private String command;
    private String input;
    private String output;
    private Integer exitCode;
    private Integer isCorrect;
    private LocalDateTime createdAt;
}
