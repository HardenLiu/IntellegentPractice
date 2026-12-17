package com.medops.module.learning;

import com.medops.common.result.Result;
import com.medops.common.security.SecurityUtils;
import com.medops.entity.LearningPath;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 学习路线与进度接口。
 */
@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
public class LearningController {

    private final LearningService learningService;

    @GetMapping("/learning-paths")
    public Result<List<LearningPath>> paths() {
        return Result.success(learningService.listPaths());
    }

    @GetMapping("/learning-paths/{id}")
    public Result<PathDetailResponse> pathDetail(@PathVariable Long id) {
        return Result.success(learningService.getPathDetail(id, SecurityUtils.getCurrentUserIdOrNull()));
    }

    @GetMapping("/learning-progress")
    public Result<List<PathProgress>> progress() {
        return Result.success(learningService.listProgress(SecurityUtils.getCurrentUserId()));
    }

    @PostMapping("/learning-progress/modules/{moduleId}/complete")
    public Result<Void> completeModule(@PathVariable Long moduleId) {
        learningService.completeModule(SecurityUtils.getCurrentUserId(), moduleId);
        return Result.success();
    }

    @PostMapping("/learning-progress/knowledge/{pointId}/complete")
    public Result<Void> completeKnowledgePoint(@PathVariable Long pointId) {
        learningService.completeKnowledgePoint(SecurityUtils.getCurrentUserId(), pointId);
        return Result.success();
    }
}
