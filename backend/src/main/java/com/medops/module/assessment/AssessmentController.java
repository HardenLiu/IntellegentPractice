package com.medops.module.assessment;

import com.medops.common.result.Result;
import com.medops.common.security.SecurityUtils;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 能力评估接口。
 */
@RestController
@RequestMapping("/api/assessment")
@RequiredArgsConstructor
public class AssessmentController {

    private final AssessmentService assessmentService;

    @GetMapping("/report")
    public Result<AbilityReport> report() {
        return Result.success(assessmentService.getReport(SecurityUtils.getCurrentUserId()));
    }
}
