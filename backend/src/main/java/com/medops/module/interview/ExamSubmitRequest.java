package com.medops.module.interview;

import java.util.List;

/** 交卷请求。 */
public record ExamSubmitRequest(List<AnswerItem> answers) {
    public record AnswerItem(Long questionId, String answer) {
    }
}
