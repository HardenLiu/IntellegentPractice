package com.medops.module.lab;

import com.medops.common.result.Result;
import com.medops.common.security.SecurityUtils;
import com.medops.module.lab.dto.EnvironmentResponse;
import com.medops.module.lab.dto.OperationResponse;
import com.medops.module.lab.dto.ScoreDetail;
import com.medops.module.lab.dto.ServerStateResponse;
import com.medops.module.lab.dto.SessionResponse;
import com.medops.module.lab.dto.SnapshotResponse;
import com.medops.module.lab.dto.StartSessionRequest;
import com.medops.module.lab.dto.TaskResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 实验室接口：环境 / 任务 / 会话 / 状态 / 评分 / 快照。
 */
@RestController
@RequestMapping("/api/labs")
@RequiredArgsConstructor
public class LabController {

    private final LabService labService;

    @GetMapping("/environments")
    public Result<List<EnvironmentResponse>> environments() {
        return Result.success(labService.listEnvironments());
    }

    @GetMapping("/environments/{environmentId}/tasks")
    public Result<List<TaskResponse>> tasks(@PathVariable Long environmentId) {
        return Result.success(labService.listTasks(environmentId));
    }

    @PostMapping("/sessions")
    public Result<SessionResponse> startSession(@RequestBody StartSessionRequest request) {
        return Result.success(labService.startSession(SecurityUtils.getCurrentUserId(), request));
    }

    @GetMapping("/sessions/active")
    public Result<SessionResponse> activeSession(@RequestParam(required = false) Long environmentId) {
        return Result.success(labService.getActiveSession(SecurityUtils.getCurrentUserId(), environmentId));
    }

    @PostMapping("/sessions/{sessionId}/finish")
    public Result<ScoreDetail> finishSession(@PathVariable Long sessionId) {
        return Result.success(labService.finishSession(SecurityUtils.getCurrentUserId(), sessionId));
    }

    @GetMapping("/sessions/{sessionId}/score")
    public Result<ScoreDetail> score(@PathVariable Long sessionId) {
        return Result.success(labService.getScoreDetail(SecurityUtils.getCurrentUserId(), sessionId));
    }

    @PostMapping("/sessions/{sessionId}/reset")
    public Result<SessionResponse> resetSession(@PathVariable Long sessionId) {
        return Result.success(labService.resetSession(SecurityUtils.getCurrentUserId(), sessionId));
    }

    @GetMapping("/sessions/{sessionId}/operations")
    public Result<List<OperationResponse>> operations(@PathVariable Long sessionId) {
        return Result.success(labService.listOperations(SecurityUtils.getCurrentUserId(), sessionId));
    }

    @GetMapping("/sessions/{sessionId}/state")
    public Result<ServerStateResponse> state(@PathVariable Long sessionId) {
        return Result.success(labService.getServerState(SecurityUtils.getCurrentUserId(), sessionId));
    }

    @PostMapping("/sessions/{sessionId}/snapshots")
    public Result<SnapshotResponse> createSnapshot(@PathVariable Long sessionId,
                                                   @RequestParam(required = false) String name) {
        return Result.success(labService.createSnapshot(SecurityUtils.getCurrentUserId(), sessionId, name));
    }

    @GetMapping("/sessions/{sessionId}/snapshots")
    public Result<List<SnapshotResponse>> snapshots(@PathVariable Long sessionId) {
        return Result.success(labService.listSnapshots(SecurityUtils.getCurrentUserId(), sessionId));
    }

    @PostMapping("/sessions/{sessionId}/snapshots/{snapshotId}/restore")
    public Result<Void> restoreSnapshot(@PathVariable Long sessionId, @PathVariable Long snapshotId) {
        labService.restoreSnapshot(SecurityUtils.getCurrentUserId(), sessionId, snapshotId);
        return Result.success(null);
    }
}
