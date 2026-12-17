package com.medops.module.dashboard;

import lombok.AllArgsConstructor;
import lombok.Data;

/**
 * 模拟医院系统状态（Phase1 为模拟快照，Phase4 接入真实拓扑/监控）。
 */
@Data
@AllArgsConstructor
public class HospitalSystem {
    private String code;
    private String name;
    private String status;
    private boolean simulated;
}
