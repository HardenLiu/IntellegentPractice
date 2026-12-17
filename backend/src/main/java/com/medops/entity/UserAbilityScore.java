package com.medops.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("user_ability_score")
public class UserAbilityScore {
    private Long id;
    private Long userId;
    private String dimension;
    private Integer score;
    private LocalDateTime updatedAt;
    private LocalDateTime createdAt;
}
