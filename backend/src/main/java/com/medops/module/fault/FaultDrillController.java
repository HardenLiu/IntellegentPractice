package com.medops.module.fault;

import com.medops.common.result.Result;
import com.medops.common.security.SecurityUtils;
import com.medops.module.lab.dto.SessionResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 故障演练接口。
 */
@RestController
@RequestMapping("/api/fault-drills")
@RequiredArgsConstructor
public class FaultDrillController {

    private final FaultDrillService faultDrillService;

    @GetMapping("/scenarios")
    public Result<List<DrillScenario>> scenarios() {
        return Result.success(faultDrillService.listScenarios());
    }

    @PostMapping("/start")
    public Result<SessionResponse> start(@RequestParam Long taskId) {
        return Result.success(faultDrillService.startDrill(SecurityUtils.getCurrentUserId(), taskId));
    }

    @GetMapping("/history")
    public Result<List<DrillHistory>> history() {
        return Result.success(faultDrillService.history(SecurityUtils.getCurrentUserId()));
    }
}
