package com.medops.module.interview;

import com.medops.common.result.PageResult;
import com.medops.common.result.Result;
import com.medops.common.security.SecurityUtils;
import com.medops.entity.ExamRecord;
import com.medops.entity.InterviewQuestion;
import com.medops.entity.UserErrorRecord;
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
 * 面试题库接口。
 */
@RestController
@RequestMapping("/api/interview")
@RequiredArgsConstructor
public class InterviewController {

    private final InterviewService interviewService;

    @GetMapping("/questions")
    public Result<PageResult<InterviewQuestion>> questions(
            @RequestParam(required = false) String category,
            @RequestParam(required = false) String type,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "20") int size) {
        return Result.success(interviewService.pageQuestions(category, type, page, size));
    }

    @GetMapping("/questions/{id}")
    public Result<InterviewQuestion> question(@PathVariable Long id) {
        return Result.success(interviewService.getQuestion(id));
    }

    @PostMapping("/exams/start")
    public Result<ExamRecord> start(@RequestParam(required = false) String category,
                                    @RequestParam(defaultValue = "10") int count) {
        return Result.success(interviewService.startExam(SecurityUtils.getCurrentUserId(), category, count));
    }

    @PostMapping("/exams/{examRecordId}/submit")
    public Result<ExamDetailResponse> submit(@PathVariable Long examRecordId,
                                             @RequestBody ExamSubmitRequest request) {
        return Result.success(interviewService.submitExam(SecurityUtils.getCurrentUserId(), examRecordId,
                request == null ? List.of() : request.answers()));
    }

    @GetMapping("/exams/{examRecordId}/paper")
    public Result<List<PaperQuestion>> paper(@PathVariable Long examRecordId) {
        return Result.success(interviewService.paperQuestions(SecurityUtils.getCurrentUserId(), examRecordId));
    }

    @GetMapping("/exams")
    public Result<List<ExamRecord>> myExams() {
        return Result.success(interviewService.myExams(SecurityUtils.getCurrentUserId()));
    }

    @GetMapping("/exams/{examRecordId}")
    public Result<ExamDetailResponse> detail(@PathVariable Long examRecordId) {
        return Result.success(interviewService.detail(SecurityUtils.getCurrentUserId(), examRecordId));
    }

    @GetMapping("/errors")
    public Result<List<UserErrorRecord>> errors() {
        return Result.success(interviewService.errorBook(SecurityUtils.getCurrentUserId()));
    }
}
