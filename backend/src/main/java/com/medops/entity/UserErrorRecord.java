package com.medops.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("user_error_record")
public class UserErrorRecord {
    private Long id;
    private Long userId;
    private Long questionId;
    private String questionType;
    private String wrongAnswer;
    private String correctAnswer;
    private Integer reviewCount;
    private LocalDateTime lastReviewedAt;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
