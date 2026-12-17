package com.medops.module.admin;

import com.medops.common.result.PageResult;
import com.medops.common.result.Result;
import com.medops.entity.InterviewQuestion;
import com.medops.entity.KnowledgePoint;
import com.medops.entity.MonitoringAlertRule;
import com.medops.entity.OperationLog;
import com.medops.entity.SimulationScenario;
import com.medops.entity.SysUser;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 后台管理接口（仅管理员可访问）。
 */
@RestController
@RequestMapping("/api/admin")
@RequiredArgsConstructor
public class AdminController {

    private final AdminService adminService;

    @GetMapping("/stats")
    public Result<AdminStats> stats() {
        return Result.success(adminService.stats());
    }

    @GetMapping("/users")
    public Result<PageResult<SysUser>> users(@RequestParam(defaultValue = "1") int page,
                                             @RequestParam(defaultValue = "10") int size,
                                             @RequestParam(required = false) String role) {
        return Result.success(adminService.users(page, size, role));
    }

    @PutMapping("/users/{id}")
    public Result<SysUser> updateUser(@PathVariable Long id, @RequestBody UserUpdateRequest request) {
        return Result.success(adminService.updateUser(id, request));
    }

    @PostMapping("/knowledge")
    public Result<KnowledgePoint> saveKnowledge(@RequestBody KnowledgePoint point) {
        return Result.success(adminService.saveKnowledge(point));
    }

    @DeleteMapping("/knowledge/{id}")
    public Result<Void> deleteKnowledge(@PathVariable Long id) {
        adminService.deleteKnowledge(id);
        return Result.success();
    }

    @PostMapping("/questions")
    public Result<InterviewQuestion> saveQuestion(@RequestBody InterviewQuestion q) {
        return Result.success(adminService.saveQuestion(q));
    }

    @DeleteMapping("/questions/{id}")
    public Result<Void> deleteQuestion(@PathVariable Long id) {
        adminService.deleteQuestion(id);
        return Result.success();
    }

    @GetMapping("/scenarios")
    public Result<List<SimulationScenario>> scenarios() {
        return Result.success(adminService.scenarios());
    }

    @PostMapping("/scenarios")
    public Result<SimulationScenario> saveScenario(@RequestBody SimulationScenario s) {
        return Result.success(adminService.saveScenario(s));
    }

    @DeleteMapping("/scenarios/{id}")
    public Result<Void> deleteScenario(@PathVariable Long id) {
        adminService.deleteScenario(id);
        return Result.success();
    }

    @GetMapping("/rules")
    public Result<List<MonitoringAlertRule>> rules() {
        return Result.success(adminService.rules());
    }

    @PostMapping("/rules")
    public Result<MonitoringAlertRule> saveRule(@RequestBody MonitoringAlertRule r) {
        return Result.success(adminService.saveRule(r));
    }

    @DeleteMapping("/rules/{id}")
    public Result<Void> deleteRule(@PathVariable Long id) {
        adminService.deleteRule(id);
        return Result.success();
    }

    @GetMapping("/audit-logs")
    public Result<PageResult<OperationLog>> auditLogs(@RequestParam(defaultValue = "1") int page,
                                                      @RequestParam(defaultValue = "20") int size,
                                                      @RequestParam(required = false) String module) {
        return Result.success(adminService.auditLogs(page, size, module));
    }
}
