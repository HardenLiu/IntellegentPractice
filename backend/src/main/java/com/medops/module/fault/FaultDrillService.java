package com.medops.module.fault;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.medops.common.exception.BusinessException;
import com.medops.entity.LabEnvironment;
import com.medops.entity.LabSession;
import com.medops.entity.LabTask;
import com.medops.mapper.LabEnvironmentMapper;
import com.medops.mapper.LabSessionMapper;
import com.medops.mapper.LabTaskMapper;
import com.medops.module.lab.LabService;
import com.medops.module.lab.dto.SessionResponse;
import com.medops.module.lab.dto.StartSessionRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * 故障演练服务：基于虚拟医院/Docker 环境任务开展故障演练。
 */
@Service
@RequiredArgsConstructor
public class FaultDrillService {

    private static final Set<String> DRILL_ENV_CODES = Set.of("hospital", "docker");

    private final LabService labService;
    private final LabEnvironmentMapper environmentMapper;
    private final LabTaskMapper taskMapper;
    private final LabSessionMapper sessionMapper;

    public List<DrillScenario> listScenarios() {
        List<LabEnvironment> envs = environmentMapper.selectList(
                new LambdaQueryWrapper<LabEnvironment>().in(LabEnvironment::getCode, DRILL_ENV_CODES));
        Map<Long, LabEnvironment> envById = envs.stream()
                .collect(Collectors.toMap(LabEnvironment::getId, Function.identity()));
        if (envById.isEmpty()) {
            return List.of();
        }
        List<LabTask> tasks = taskMapper.selectList(new LambdaQueryWrapper<LabTask>()
                .in(LabTask::getEnvironmentId, envById.keySet())
                .orderByAsc(LabTask::getSortOrder));
        List<DrillScenario> result = new ArrayList<>();
        for (LabTask t : tasks) {
            LabEnvironment env = envById.get(t.getEnvironmentId());
            result.add(new DrillScenario(env.getId(), env.getName(), env.getCode(), t.getId(),
                    t.getTitle(), t.getDescription(), t.getObjective(), t.getBackground(),
                    t.getSymptom(), t.getDifficultyLevel(), t.getScore()));
        }
        return result;
    }

    public SessionResponse startDrill(Long userId, Long taskId) {
        LabTask task = taskMapper.selectById(taskId);
        if (task == null) {
            throw BusinessException.notFound("演练任务不存在");
        }
        LabEnvironment env = environmentMapper.selectById(task.getEnvironmentId());
        if (env == null || !DRILL_ENV_CODES.contains(env.getCode())) {
            throw new BusinessException("该任务不是故障演练任务");
        }
        return labService.startSession(userId, new StartSessionRequest(env.getId(), taskId));
    }

    public List<DrillHistory> history(Long userId) {
        List<LabEnvironment> envs = environmentMapper.selectList(
                new LambdaQueryWrapper<LabEnvironment>().in(LabEnvironment::getCode, DRILL_ENV_CODES));
        Map<Long, String> envName = envs.stream()
                .collect(Collectors.toMap(LabEnvironment::getId, LabEnvironment::getName));
        List<LabSession> sessions = sessionMapper.selectList(new LambdaQueryWrapper<LabSession>()
                .eq(LabSession::getUserId, userId)
                .in(LabSession::getEnvironmentId, envName.keySet())
                .orderByDesc(LabSession::getStartedAt));
        List<DrillHistory> result = new ArrayList<>();
        for (LabSession s : sessions) {
            String taskTitle = null;
            if (s.getTaskId() != null) {
                LabTask t = taskMapper.selectById(s.getTaskId());
                taskTitle = t == null ? null : t.getTitle();
            }
            result.add(new DrillHistory(s.getId(), envName.getOrDefault(s.getEnvironmentId(), ""),
                    taskTitle, s.getStatus(), s.getScore(), s.getStartedAt(), s.getEndedAt()));
        }
        return result;
    }
}
