package com.medops.module.interview;

import com.medops.entity.ExamRecord;

import java.util.List;

/** 考试详情：考试记录 + 逐题答题详情。 */
public record ExamDetailResponse(ExamRecord exam, List<AnswerDetail> answers) {
    public record AnswerDetail(Long questionId, String question, String options,
                               String userAnswer, String correctAnswer, boolean correct, String analysis) {
    }
}
