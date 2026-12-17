package com.medops.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("simulation_event")
public class SimulationEvent {
    private Long id;
    private Long instanceId;
    private String type;
    private String payload;
    private LocalDateTime createdAt;
}
