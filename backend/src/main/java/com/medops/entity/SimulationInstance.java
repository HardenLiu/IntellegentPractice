package com.medops.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.time.LocalDateTime;

@Data
@EqualsAndHashCode(callSuper = true)
@TableName("simulation_instance")
public class SimulationInstance extends BaseEntity {
    private Long scenarioId;
    private Long userId;
    private String status;
    private String currentState;
    private LocalDateTime startedAt;
    private LocalDateTime endedAt;
    private Integer score;
}
