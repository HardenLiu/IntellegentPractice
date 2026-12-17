package com.medops.module.lab;

import com.medops.common.result.Result;
import com.medops.common.security.SecurityUtils;
import com.medops.module.lab.dto.EnvironmentResponse;
import com.medops.module.lab.dto.OperationResponse;
import com.medops.module.lab.dto.SessionResponse;
import com.medops.module.lab.dto.StartSessionRequest;
import com.medops.module.lab.dto.TaskResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 实验室接口：环境 / 任务 / 会话 / 操作记录。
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

    @GetMapping("/tasks/{taskId}")
    public Result<TaskResponse> task(@PathVariable Long taskId) {
        return Result.success(labService.getTask(taskId));
    }

    @PostMapping("/sessions")
    public Result<SessionResponse> startSession(@RequestBody StartSessionRequest request) {
        return Result.success(labService.startSession(SecurityUtils.getCurrentUserId(), request));
    }

    @GetMapping("/sessions/active")
    public Result<SessionResponse> activeSession() {
        return Result.success(labService.getActiveSession(SecurityUtils.getCurrentUserId()));
    }

    @PostMapping("/sessions/{sessionId}/finish")
    public Result<SessionResponse> finishSession(@PathVariable Long sessionId) {
        return Result.success(labService.finishSession(SecurityUtils.getCurrentUserId(), sessionId));
    }

    @GetMapping("/sessions/{sessionId}/operations")
    public Result<List<OperationResponse>> operations(@PathVariable Long sessionId) {
        return Result.success(labService.listOperations(SecurityUtils.getCurrentUserId(), sessionId));
    }
}
