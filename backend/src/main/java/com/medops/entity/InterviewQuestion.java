package com.medops.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;

@Data
@EqualsAndHashCode(callSuper = true)
@TableName("interview_question")
public class InterviewQuestion extends BaseEntity {
    private String category;
    private String type;
    private String question;
    private String options;
    private String answer;
    private String analysis;
    private String difficultyLevel;
    private String tags;
}
