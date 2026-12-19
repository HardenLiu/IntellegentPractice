package com.medops.module.lab;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.medops.common.exception.BusinessException;
import com.medops.entity.LabEnvironment;
import com.medops.entity.LabOperationRecord;
import com.medops.entity.LabSession;
import com.medops.entity.LabSnapshot;
import com.medops.entity.LabTask;
import com.medops.mapper.LabEnvironmentMapper;
import com.medops.mapper.LabOperationRecordMapper;
import com.medops.mapper.LabSessionMapper;
import com.medops.mapper.LabSnapshotMapper;
import com.medops.mapper.LabTaskMapper;
import com.medops.module.lab.dto.EnvironmentResponse;
import com.medops.module.lab.dto.OperationResponse;
import com.medops.module.lab.dto.ScoreDetail;
import com.medops.module.lab.dto.ServerStateResponse;
import com.medops.module.lab.dto.SessionResponse;
import com.medops.module.lab.dto.SnapshotResponse;
import com.medops.module.lab.dto.StartSessionRequest;
import com.medops.module.lab.dto.TaskResponse;
import com.medops.module.lab.sim.SimulatedSystem;
import com.medops.module.lab.sim.VirtualServiceManager;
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
 * 实验室服务：三环境、任务、会话、状态驱动评分、快照/恢复/重置。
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
    private final LabSnapshotMapper snapshotMapper;
    private final SessionStateStore stateStore;
    private final ObjectMapper objectMapper;

    // ---------------- 环境与任务 ----------------

    public List<EnvironmentResponse> listEnvironments() {
        List<LabEnvironment> envs = environmentMapper.selectList(
                new LambdaQueryWrapper<LabEnvironment>().orderByAsc(LabEnvironment::getId));
        List<EnvironmentResponse> result = new ArrayList<>();
        for (LabEnvironment env : envs) {
            long taskCount = taskMapper.selectCount(
                    new LambdaQueryWrapper<LabTask>().eq(LabTask::getEnvironmentId, env.getId()));
            result.add(new EnvironmentResponse(env.getId(), env.getName(), env.getCode(),
                    env.getType(), env.getDescription(), env.getHostname(), env.getIp(),
                    env.getOs(), env.getCpu(), env.getMemoryMb(), env.getDiskMb(), taskCount));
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

    private TaskResponse toTaskResponse(LabTask task) {
        return new TaskResponse(task.getId(), task.getEnvironmentId(), task.getTitle(),
                task.getDescription(), task.getObjective(), task.getBackground(), task.getSymptom(),
                task.getHints(), task.getScore(), task.getDifficultyLevel(), task.getSortOrder());
    }

    // ---------------- 会话 ----------------

    @Transactional
    public SessionResponse startSession(Long userId, StartSessionRequest request) {
        if (request.environmentId() == null) {
            throw new BusinessException("请指定实验环境");
        }
        LabEnvironment env = environmentMapper.selectById(request.environmentId());
        if (env == null) {
            throw BusinessException.notFound("实验环境不存在");
        }
        LabTask task = null;
        if (request.taskId() != null) {
            task = taskMapper.selectById(request.taskId());
            if (task == null || !task.getEnvironmentId().equals(request.environmentId())) {
                throw new BusinessException("任务与环境不匹配");
            }
        }
        // 同一环境下不允许并存多个进行中的会话：先结束旧会话，避免「详情/终端」指向不同会话
        List<LabSession> running = sessionMapper.selectList(new LambdaQueryWrapper<LabSession>()
                .eq(LabSession::getUserId, userId)
                .eq(LabSession::getEnvironmentId, request.environmentId())
                .eq(LabSession::getStatus, STATUS_RUNNING));
        for (LabSession old : running) {
            old.setStatus(STATUS_COMPLETED);
            old.setEndedAt(LocalDateTime.now());
            sessionMapper.updateById(old);
            stateStore.remove(old.getId());
        }

        SimulatedSystem state = SimulatedSystem.create(env.getCode());
        if (task != null) {
            FaultInjector.apply(state, task.getInitialState(), objectMapper);
        }
        LabSession session = new LabSession();
        session.setUserId(userId);
        session.setEnvironmentId(request.environmentId());
        session.setTaskId(request.taskId());
        session.setStatus(STATUS_RUNNING);
        session.setStartedAt(LocalDateTime.now());
        session.setStateJson(serialize(state));
        sessionMapper.insert(session);
        stateStore.put(session.getId(), state);
        return toSessionResponse(session);
    }

    /**
     * 查询进行中的会话。environmentId 不为空时只看该环境的会话，
     * 避免在 A 环境的实验页拿到 B 环境的会话（任务描述与终端环境错配）。
     */
    public SessionResponse getActiveSession(Long userId, Long environmentId) {
        LambdaQueryWrapper<LabSession> query = new LambdaQueryWrapper<LabSession>()
                .eq(LabSession::getUserId, userId)
                .eq(LabSession::getStatus, STATUS_RUNNING);
        if (environmentId != null) {
            query.eq(LabSession::getEnvironmentId, environmentId);
        }
        LabSession session = sessionMapper.selectOne(
                query.orderByDesc(LabSession::getStartedAt).last("LIMIT 1"));
        return session == null ? null : toSessionResponse(session);
    }

    @Transactional
    public ScoreDetail finishSession(Long userId, Long sessionId) {
        LabSession session = requireSession(sessionId, userId);
        SimulatedSystem state = getSessionState(userId, sessionId);
        ScoreDetail detail = computeScoreDetail(session, state);
        if (!STATUS_COMPLETED.equals(session.getStatus())) {
            session.setStatus(STATUS_COMPLETED);
            session.setEndedAt(LocalDateTime.now());
            session.setScore(detail.score());
            session.setStateJson(serialize(state));
            sessionMapper.updateById(session);
        }
        return detail;
    }

    public ScoreDetail getScoreDetail(Long userId, Long sessionId) {
        LabSession session = requireSession(sessionId, userId);
        return computeScoreDetail(session, getSessionState(userId, sessionId));
    }

    @Transactional
    public SessionResponse resetSession(Long userId, Long sessionId) {
        LabSession session = requireSession(sessionId, userId);
        LabEnvironment env = environmentMapper.selectById(session.getEnvironmentId());
        LabTask task = session.getTaskId() == null ? null : taskMapper.selectById(session.getTaskId());
        SimulatedSystem state = SimulatedSystem.create(env.getCode());
        if (task != null) {
            FaultInjector.apply(state, task.getInitialState(), objectMapper);
        }
        stateStore.put(sessionId, state);
        session.setStateJson(serialize(state));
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

    // ---------------- 状态（供 WebSocket 与前端） ----------------

    public SimulatedSystem getSessionState(Long userId, Long sessionId) {
        LabSession session = requireSession(sessionId, userId);
        SimulatedSystem state = stateStore.get(sessionId);
        if (state == null) {
            state = deserialize(session.getStateJson());
            if (state != null) {
                stateStore.put(sessionId, state);
            }
        }
        return state;
    }

    public void saveState(Long userId, Long sessionId) {
        SimulatedSystem state = stateStore.get(sessionId);
        if (state == null) {
            return;
        }
        LabSession session = sessionMapper.selectById(sessionId);
        if (session == null || !session.getUserId().equals(userId)) {
            return;
        }
        session.setStateJson(serialize(state));
        sessionMapper.updateById(session);
    }

    public ServerStateResponse getServerState(Long userId, Long sessionId) {
        LabSession session = requireSession(sessionId, userId);
        SimulatedSystem state = getSessionState(userId, sessionId);
        LabEnvironment env = environmentMapper.selectById(session.getEnvironmentId());
        if (state == null) {
            throw new BusinessException("会话状态不存在");
        }
        List<ServerStateResponse.ServiceStateResponse> services = new ArrayList<>();
        for (VirtualServiceManager.ServiceState st : state.getServices().list()) {
            services.add(new ServerStateResponse.ServiceStateResponse(st.getName(), st.getDescription(),
                    st.isRunning(), st.isEnabled(), state.serviceHealth(st.getName()), new ArrayList<>(st.getPorts())));
        }
        return new ServerStateResponse(env.getName(), env.getCode(), state.hostname(), state.primaryIp(),
                env.getOs() == null ? "Ubuntu Server 24.04" : env.getOs(),
                state.getResources().getCpuCount(), round1(state.cpuUsagePercent()),
                state.memTotalMb(), round1(state.memUsedMb()), state.diskTotalMb(), state.diskUsedMb(),
                state.currentUser(), state.getCwd(), services, state.listeningPorts());
    }

    // ---------------- 快照 ----------------

    @Transactional
    public SnapshotResponse createSnapshot(Long userId, Long sessionId, String name) {
        requireSession(sessionId, userId);
        SimulatedSystem state = getSessionState(userId, sessionId);
        if (state == null) {
            throw new BusinessException("会话状态不存在");
        }
        LabSnapshot snap = new LabSnapshot();
        snap.setSessionId(sessionId);
        snap.setUserId(userId);
        snap.setName(name == null || name.isBlank() ? "快照 " + LocalDateTime.now() : name);
        snap.setStateJson(serialize(state));
        snap.setCreatedAt(LocalDateTime.now());
        snapshotMapper.insert(snap);
        return new SnapshotResponse(snap.getId(), snap.getName(), snap.getCreatedAt());
    }

    public List<SnapshotResponse> listSnapshots(Long userId, Long sessionId) {
        requireSession(sessionId, userId);
        List<LabSnapshot> snaps = snapshotMapper.selectList(
                new LambdaQueryWrapper<LabSnapshot>()
                        .eq(LabSnapshot::getSessionId, sessionId)
                        .orderByAsc(LabSnapshot::getId));
        return snaps.stream().map(s -> new SnapshotResponse(s.getId(), s.getName(), s.getCreatedAt())).toList();
    }

    @Transactional
    public void restoreSnapshot(Long userId, Long sessionId, Long snapshotId) {
        requireSession(sessionId, userId);
        LabSnapshot snap = snapshotMapper.selectById(snapshotId);
        if (snap == null || !snap.getSessionId().equals(sessionId)) {
            throw BusinessException.notFound("快照不存在");
        }
        SimulatedSystem state = deserialize(snap.getStateJson());
        if (state == null) {
            throw new BusinessException("快照状态损坏，无法恢复");
        }
        stateStore.put(sessionId, state);
        LabSession session = sessionMapper.selectById(sessionId);
        session.setStateJson(snap.getStateJson());
        sessionMapper.updateById(session);
    }

    // ---------------- 操作记录（供终端调用） ----------------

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

    // ---------------- 评分 ----------------

    private ScoreDetail computeScoreDetail(LabSession session, SimulatedSystem state) {
        if (session.getTaskId() == null || state == null) {
            return new ScoreDetail(0, true, 0, 0, 0, 0, 0, 0, 0, 0, List.of(), null);
        }
        LabTask task = taskMapper.selectById(session.getTaskId());
        if (task == null) {
            return new ScoreDetail(0, true, 0, 0, 0, 0, 0, 0, 0, 0, List.of(), null);
        }
        List<String> expected = parseList(task.getExpectedCommands());
        List<String> diagnosis = parseList(task.getDiagnosisCommands());
        List<String> verify = parseList(task.getVerifyCommands());
        List<ConditionEvaluator.ConditionResult> conditions =
                ConditionEvaluator.evaluate(state, task.getTargetState(), objectMapper);

        List<LabOperationRecord> records = operationMapper.selectList(
                new LambdaQueryWrapper<LabOperationRecord>().eq(LabOperationRecord::getSessionId, session.getId()));
        Set<String> mExp = new HashSet<>();
        Set<String> mDiag = new HashSet<>();
        Set<String> mVer = new HashSet<>();
        for (LabOperationRecord r : records) {
            String cmd = r.getCommand() == null ? "" : r.getCommand();
            for (String e : expected) {
                if (matches(e, cmd)) {
                    mExp.add(e);
                }
            }
            for (String d : diagnosis) {
                if (matches(d, cmd)) {
                    mDiag.add(d);
                }
            }
            for (String v : verify) {
                if (matches(v, cmd)) {
                    mVer.add(v);
                }
            }
        }

        int stateMet = (int) conditions.stream().filter(c -> c.met).count();
        int stateTotal = conditions.size();
        double stateRatio = stateTotal == 0 ? 1.0 : stateMet / (double) stateTotal;
        double opRatio = expected.isEmpty() ? 1.0 : mExp.size() / (double) expected.size();
        double diagRatio = diagnosis.isEmpty() ? 1.0 : mDiag.size() / (double) diagnosis.size();
        double verRatio = verify.isEmpty() ? 1.0 : mVer.size() / (double) verify.size();
        double ratio = 0.4 * stateRatio + 0.3 * opRatio + 0.2 * diagRatio + 0.1 * verRatio;
        int score = (int) Math.round(task.getScore() * ratio);
        boolean completed = stateTotal == 0 || stateMet == stateTotal;
        List<String> unmet = conditions.stream().filter(c -> !c.met).map(c -> c.description).toList();
        return new ScoreDetail(score, completed, stateMet, stateTotal,
                mExp.size(), expected.size(), mDiag.size(), diagnosis.size(), mVer.size(), verify.size(),
                unmet, task.getSolution());
    }

    private int computeCorrect(LabSession session, String command) {
        if (session.getTaskId() == null) {
            return 0;
        }
        LabTask task = taskMapper.selectById(session.getTaskId());
        if (task == null) {
            return 0;
        }
        for (String e : parseList(task.getExpectedCommands())) {
            if (matches(e, command)) {
                return 1;
            }
        }
        for (String d : parseList(task.getDiagnosisCommands())) {
            if (matches(d, command)) {
                return 1;
            }
        }
        for (String v : parseList(task.getVerifyCommands())) {
            if (matches(v, command)) {
                return 1;
            }
        }
        return 0;
    }

    private boolean matches(String expected, String actual) {
        String cmd = actual == null ? "" : actual.trim();
        String exp = expected == null ? "" : expected.trim();
        if (exp.isEmpty() || cmd.isEmpty()) {
            return false;
        }
        if (cmd.equals(exp) || cmd.startsWith(exp + " ") || exp.startsWith(cmd + " ")) {
            return true;
        }
        // 任务里的期望命令常是片段（如 SQL 语句、命令名），出现在整条命令中即视为命中
        return containsFragment(cmd, exp);
    }

    /** 片段匹配：大小写不敏感，且两侧必须是词边界（避免 kill 命中 pkill）。 */
    private boolean containsFragment(String haystack, String needle) {
        String h = haystack.toLowerCase();
        String n = needle.toLowerCase();
        int idx = h.indexOf(n);
        while (idx >= 0) {
            boolean leftOk = idx == 0 || !isWordChar(h.charAt(idx - 1));
            int end = idx + n.length();
            boolean rightOk = end >= h.length() || !isWordChar(h.charAt(end));
            if (leftOk && rightOk) {
                return true;
            }
            idx = h.indexOf(n, idx + 1);
        }
        return false;
    }

    private boolean isWordChar(char c) {
        return Character.isLetterOrDigit(c) || c == '_' || c == '-';
    }

    private List<String> parseList(String json) {
        if (json == null || json.isBlank()) {
            return List.of();
        }
        try {
            return objectMapper.readValue(json, new TypeReference<List<String>>() {
            });
        } catch (Exception e) {
            log.warn("解析命令列表失败: {}", json);
            return List.of();
        }
    }

    // ---------------- 序列化 ----------------

    private String serialize(SimulatedSystem sys) {
        try {
            return objectMapper.writeValueAsString(sys);
        } catch (Exception e) {
            log.warn("序列化会话状态失败: {}", e.getMessage());
            return null;
        }
    }

    private SimulatedSystem deserialize(String json) {
        if (json == null || json.isBlank()) {
            return null;
        }
        try {
            return objectMapper.readValue(json, SimulatedSystem.class);
        } catch (Exception e) {
            log.warn("反序列化会话状态失败: {}", e.getMessage());
            return null;
        }
    }

    // ---------------- 工具 ----------------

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

    private double round1(double v) {
        return Math.round(v * 10.0) / 10.0;
    }

    private String truncate(String value, int max) {
        if (value == null) {
            return null;
        }
        return value.length() <= max ? value : value.substring(0, max);
    }
}
