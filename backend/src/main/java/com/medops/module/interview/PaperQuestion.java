package com.medops.module.interview;

/** 试卷题目（不含答案与解析，供答题界面渲染）。 */
public record PaperQuestion(Long questionId, String type, String question, String options) {
}
