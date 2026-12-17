package com.medops.module.lab;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.medops.common.exception.BusinessException;
import com.medops.entity.LabEnvironment;
import com.medops.entity.LabOperationRecord;
import com.medops.entity.LabSession;
import com.medops.entity.LabTask;
import com.medops.mapper.LabEnvironmentMapper;
import com.medops.mapper.LabOperationRecordMapper;
import com.medops.mapper.LabSessionMapper;
import com.medops.mapper.LabTaskMapper;
import com.medops.module.lab.dto.EnvironmentResponse;
import com.medops.module.lab.dto.OperationResponse;
import com.medops.module.lab.dto.SessionResponse;
import com.medops.module.lab.dto.StartSessionRequest;
import com.medops.module.lab.dto.TaskResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * 实验室服务：环境 / 任务 / 会话 / 操作记录。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class LabService {

    private static final String STATUS_RUNNING = "RUNNING";
    private static final String STATUS_COMPLETED = "COMPLETED";

    private final LabEnvironmentMapper environmentMapper;
    private final LabTaskMapper taskMapper;
    private final LabSessionMapper sessionMapper;
    private final LabOperationRecordMapper operationMapper;
    private final ObjectMapper objectMapper;

    // ---------- 环境与任务 ----------

    public List<EnvironmentResponse> listEnvironments() {
        List<LabEnvironment> envs = environmentMapper.selectList(
                new LambdaQueryWrapper<LabEnvironment>().orderByAsc(LabEnvironment::getId));
        List<EnvironmentResponse> result = new ArrayList<>();
        for (LabEnvironment env : envs) {
            long taskCount = taskMapper.selectCount(
                    new LambdaQueryWrapper<LabTask>().eq(LabTask::getEnvironmentId, env.getId()));
            result.add(new EnvironmentResponse(env.getId(), env.getName(), env.getCode(),
                    env.getType(), env.getDescription(), taskCount));
        }
        return result;
    }

    public List<TaskResponse> listTasks(Long environmentId) {
        List<LabTask> tasks = taskMapper.selectList(
                new LambdaQueryWrapper<LabTask>()
                        .eq(LabTask::getEnvironmentId, environmentId)
                        .orderByAsc(LabTask::getSortOrder));
        return tasks.stream().map(this::toTaskResponse).toList();
    }

    public TaskResponse getTask(Long taskId) {
        LabTask task = requireTask(taskId);
        return toTaskResponse(task);
    }

    private TaskResponse toTaskResponse(LabTask task) {
        return new TaskResponse(task.getId(), task.getEnvironmentId(), task.getTitle(),
                task.getDescription(), task.getObjective(), task.getScore(),
                task.getDifficultyLevel(), task.getSortOrder());
    }

    // ---------- 会话 ----------

    @Transactional
    public SessionResponse startSession(Long userId, StartSessionRequest request) {
        if (request.environmentId() == null) {
            throw new BusinessException("请指定实验环境");
        }
        LabEnvironment env = environmentMapper.selectById(request.environmentId());
        if (env == null) {
            throw BusinessException.notFound("实验环境不存在");
        }
        if (request.taskId() != null) {
            LabTask task = taskMapper.selectById(request.taskId());
            if (task == null || !task.getEnvironmentId().equals(request.environmentId())) {
                throw new BusinessException("任务与环境不匹配");
            }
        }
        LabSession session = new LabSession();
        session.setUserId(userId);
        session.setEnvironmentId(request.environmentId());
        session.setTaskId(request.taskId());
        session.setStatus(STATUS_RUNNING);
        session.setStartedAt(LocalDateTime.now());
        sessionMapper.insert(session);
        return toSessionResponse(session);
    }

    public SessionResponse getActiveSession(Long userId) {
        LabSession session = sessionMapper.selectOne(
                new LambdaQueryWrapper<LabSession>()
                        .eq(LabSession::getUserId, userId)
                        .eq(LabSession::getStatus, STATUS_RUNNING)
                        .orderByDesc(LabSession::getStartedAt)
                        .last("LIMIT 1"));
        return session == null ? null : toSessionResponse(session);
    }

    @Transactional
    public SessionResponse finishSession(Long userId, Long sessionId) {
        LabSession session = requireSession(sessionId, userId);
        if (STATUS_COMPLETED.equals(session.getStatus())) {
            return toSessionResponse(session);
        }
        session.setStatus(STATUS_COMPLETED);
        session.setEndedAt(LocalDateTime.now());
        session.setScore(computeScore(session));
        sessionMapper.updateById(session);
        return toSessionResponse(session);
    }

    public List<OperationResponse> listOperations(Long userId, Long sessionId) {
        requireSession(sessionId, userId);
        List<LabOperationRecord> records = operationMapper.selectList(
                new LambdaQueryWrapper<LabOperationRecord>()
                        .eq(LabOperationRecord::getSessionId, sessionId)
                        .orderByAsc(LabOperationRecord::getId));
        return records.stream().map(r -> new OperationResponse(r.getId(), r.getCommand(),
                r.getOutput(), r.getExitCode() == null ? 0 : r.getExitCode(),
                r.getIsCorrect() == null ? 0 : r.getIsCorrect(), r.getCreatedAt())).toList();
    }

    // ---------- 操作记录（供终端调用） ----------

    public void recordOperation(Long sessionId, Long userId, String command, String output, int exitCode) {
        if (sessionId == null) {
            return;
        }
        LabSession session = sessionMapper.selectById(sessionId);
        if (session == null || !session.getUserId().equals(userId)) {
            return;
        }
        LabOperationRecord record = new LabOperationRecord();
        record.setSessionId(sessionId);
        record.setUserId(userId);
        record.setCommand(truncate(command, 512));
        record.setOutput(truncate(output, 4000));
        record.setExitCode(exitCode);
        record.setIsCorrect(computeCorrect(session, command));
        record.setCreatedAt(LocalDateTime.now());
        operationMapper.insert(record);
    }

    // ---------- 内部工具 ----------

    private int computeCorrect(LabSession session, String command) {
        if (session.getTaskId() == null) {
            return 0;
        }
        LabTask task = taskMapper.selectById(session.getTaskId());
        if (task == null) {
            return 0;
        }
        for (String expected : parseExpected(task.getExpectedCommands())) {
            if (matches(expected, command)) {
                return 1;
            }
        }
        return 0;
    }

    private Integer computeScore(LabSession session) {
        if (session.getTaskId() == null) {
            return null;
        }
        LabTask task = taskMapper.selectById(session.getTaskId());
        if (task == null) {
            return null;
        }
        List<String> expected = parseExpected(task.getExpectedCommands());
        if (expected.isEmpty()) {
            return task.getScore();
        }
        List<LabOperationRecord> records = operationMapper.selectList(
                new LambdaQueryWrapper<LabOperationRecord>().eq(LabOperationRecord::getSessionId, session.getId()));
        Set<String> matched = new HashSet<>();
        for (LabOperationRecord record : records) {
            for (String exp : expected) {
                if (matches(exp, record.getCommand())) {
                    matched.add(exp);
                }
            }
        }
        return (int) Math.round(task.getScore() * matched.size() / (double) expected.size());
    }

    private boolean matches(String expected, String actual) {
        String cmd = actual == null ? "" : actual.trim();
        String exp = expected == null ? "" : expected.trim();
        // 允许省略可选参数/标志：双向前缀匹配
        return cmd.equals(exp) || cmd.startsWith(exp + " ") || exp.startsWith(cmd + " ");
    }

    private List<String> parseExpected(String expectedCommands) {
        if (expectedCommands == null || expectedCommands.isBlank()) {
            return List.of();
        }
        try {
            return objectMapper.readValue(expectedCommands, new TypeReference<List<String>>() {
            });
        } catch (Exception e) {
            log.warn("解析 expected_commands 失败: {}", expectedCommands);
            return List.of();
        }
    }

    private LabSession requireSession(Long sessionId, Long userId) {
        LabSession session = sessionMapper.selectById(sessionId);
        if (session == null) {
            throw BusinessException.notFound("实验会话不存在");
        }
        if (!session.getUserId().equals(userId)) {
            throw BusinessException.forbidden("无权访问该会话");
        }
        return session;
    }

    private LabTask requireTask(Long taskId) {
        LabTask task = taskMapper.selectById(taskId);
        if (task == null) {
            throw BusinessException.notFound("实验任务不存在");
        }
        return task;
    }

    private SessionResponse toSessionResponse(LabSession session) {
        String envName = null;
        LabEnvironment env = environmentMapper.selectById(session.getEnvironmentId());
        if (env != null) {
            envName = env.getName();
        }
        String taskTitle = null;
        if (session.getTaskId() != null) {
            LabTask task = taskMapper.selectById(session.getTaskId());
            if (task != null) {
                taskTitle = task.getTitle();
            }
        }
        return new SessionResponse(session.getId(), session.getEnvironmentId(), envName,
                session.getTaskId(), taskTitle, session.getStatus(), session.getStartedAt(),
                session.getEndedAt(), session.getScore());
    }

    private String truncate(String value, int max) {
        if (value == null) {
            return null;
        }
        return value.length() <= max ? value : value.substring(0, max);
    }
}
