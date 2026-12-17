package com.medops.module.knowledge;

import com.medops.common.result.PageResult;
import com.medops.common.result.Result;
import com.medops.entity.KnowledgePoint;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 知识库接口。
 */
@RestController
@RequestMapping("/api/knowledge")
@RequiredArgsConstructor
public class KnowledgeController {

    private final KnowledgeService knowledgeService;

    @GetMapping("/categories")
    public Result<List<String>> categories() {
        return Result.success(knowledgeService.listCategories());
    }

    @GetMapping("/points")
    public Result<PageResult<KnowledgePoint>> points(
            @RequestParam(required = false) Long moduleId,
            @RequestParam(required = false) String category,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "20") int size) {
        return Result.success(knowledgeService.pagePoints(moduleId, category, page, size));
    }

    @GetMapping("/points/{id}")
    public Result<KnowledgePoint> point(@PathVariable Long id) {
        return Result.success(knowledgeService.getPoint(id));
    }

    @GetMapping("/modules/{moduleId}/points")
    public Result<List<KnowledgePoint>> pointsByModule(@PathVariable Long moduleId) {
        return Result.success(knowledgeService.listByModule(moduleId));
    }
}
