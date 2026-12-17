package com.medops.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;

@Data
@EqualsAndHashCode(callSuper = true)
@TableName("lab_task")
public class LabTask extends BaseEntity {
    private Long environmentId;
    private String title;
    private String description;
    private String objective;
    private String expectedCommands;
    private Integer score;
    private String difficultyLevel;
    private Integer sortOrder;
    private String background;
    private String symptom;
    private String initialState;
    private String targetState;
    private String hints;
    private String solution;
    private String diagnosisCommands;
    private String verifyCommands;
}
