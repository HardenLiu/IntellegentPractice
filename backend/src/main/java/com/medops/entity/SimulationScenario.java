package com.medops.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;

@Data
@EqualsAndHashCode(callSuper = true)
@TableName("simulation_scenario")
public class SimulationScenario extends BaseEntity {
    private String name;
    private String code;
    private String category;
    private String background;
    private String businessImpact;
    private String rootCause;
    private String diagnosisSteps;
    private String recoveryCondition;
    private String scoringRule;
    private String difficultyLevel;
    private String initialState;
    private String initialLogs;
}
