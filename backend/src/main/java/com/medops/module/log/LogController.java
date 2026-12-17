package com.medops.module.log;

import com.medops.common.result.PageResult;
import com.medops.common.result.Result;
import com.medops.common.security.SecurityUtils;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 日志中心接口。
 */
@RestController
@RequestMapping("/api/logs")
@RequiredArgsConstructor
public class LogController {

    private final LogService logService;

    @GetMapping
    public Result<PageResult<LogEntryResponse>> query(
            @RequestParam(required = false) String unit,
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String level,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "50") int size) {
        return Result.success(logService.query(SecurityUtils.getCurrentUserId(), unit, keyword, level, page, size));
    }

    @GetMapping("/sources")
    public Result<List<String>> sources() {
        return Result.success(logService.sources(SecurityUtils.getCurrentUserId()));
    }
}
