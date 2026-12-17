package com.medops.module.monitoring;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.medops.entity.LabEnvironment;
import com.medops.entity.LabSession;
import com.medops.mapper.LabEnvironmentMapper;
import com.medops.mapper.LabSessionMapper;
import com.medops.module.lab.SessionStateStore;
import com.medops.module.lab.sim.SimulatedSystem;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * 活动虚拟医院状态提供器：优先读取用户进行中的医院实验会话状态，
 * 否则返回默认健康的虚拟医院状态（模拟数据，不落库）。
 */
@Component
@RequiredArgsConstructor
public class HospitalStateProvider {

    private final LabSessionMapper sessionMapper;
    private final LabEnvironmentMapper environmentMapper;
    private final SessionStateStore stateStore;

    public SimulatedSystem getHospitalState(Long userId) {
        LabEnvironment hospitalEnv = environmentMapper.selectOne(
                new LambdaQueryWrapper<LabEnvironment>().eq(LabEnvironment::getCode, "hospital"));
        if (hospitalEnv != null) {
            LabSession session = sessionMapper.selectOne(
                    new LambdaQueryWrapper<LabSession>()
                            .eq(LabSession::getUserId, userId)
                            .eq(LabSession::getEnvironmentId, hospitalEnv.getId())
                            .eq(LabSession::getStatus, "RUNNING")
                            .orderByDesc(LabSession::getStartedAt)
                            .last("LIMIT 1"));
            if (session != null) {
                SimulatedSystem state = stateStore.get(session.getId());
                if (state != null) {
                    return state;
                }
            }
        }
        return SimulatedSystem.create("hospital");
    }
}
