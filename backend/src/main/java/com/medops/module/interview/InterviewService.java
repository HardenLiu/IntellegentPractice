package com.medops.module.interview;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.medops.common.exception.BusinessException;
import com.medops.common.result.PageResult;
import com.medops.entity.ExamRecord;
import com.medops.entity.InterviewQuestion;
import com.medops.entity.UserAnswerRecord;
import com.medops.entity.UserErrorRecord;
import com.medops.mapper.ExamRecordMapper;
import com.medops.mapper.InterviewQuestionMapper;
import com.medops.mapper.UserAnswerRecordMapper;
import com.medops.mapper.UserErrorRecordMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 面试题库服务：浏览题库、随机模考、交卷判分、错题本。
 */
@Service
@RequiredArgsConstructor
public class InterviewService {

    private final InterviewQuestionMapper questionMapper;
    private final ExamRecordMapper examMapper;
    private final UserAnswerRecordMapper answerMapper;
    private final UserErrorRecordMapper errorMapper;

    public PageResult<InterviewQuestion> pageQuestions(String category, String type, int page, int size) {
        LambdaQueryWrapper<InterviewQuestion> qw = new LambdaQueryWrapper<>();
        if (category != null && !category.isBlank()) {
            qw.eq(InterviewQuestion::getCategory, category);
        }
        if (type != null && !type.isBlank()) {
            qw.eq(InterviewQuestion::getType, type);
        }
        qw.orderByAsc(InterviewQuestion::getId);
        Page<InterviewQuestion> p = questionMapper.selectPage(new Page<>(page, size), qw);
        // 浏览模式隐藏答案与解析
        p.getRecords().forEach(q -> {
            q.setAnswer(null);
            q.setAnalysis(null);
        });
        return PageResult.of(p);
    }

    public InterviewQuestion getQuestion(Long id) {
        InterviewQuestion q = questionMapper.selectById(id);
        if (q == null) {
            throw BusinessException.notFound("题目不存在");
        }
        return q;
    }

    @Transactional
    public ExamRecord startExam(Long userId, String category, int count) {
        LambdaQueryWrapper<InterviewQuestion> qw = new LambdaQueryWrapper<>();
        if (category != null && !category.isBlank()) {
            qw.eq(InterviewQuestion::getCategory, category);
        }
        List<InterviewQuestion> pool = questionMapper.selectList(qw);
        if (pool.isEmpty()) {
            throw new BusinessException("暂无可用题目");
        }
        Collections.shuffle(pool);
        int n = Math.min(count > 0 ? count : 10, pool.size());
        List<InterviewQuestion> selected = pool.subList(0, n);

        ExamRecord exam = new ExamRecord();
        exam.setUserId(userId);
        exam.setExamType(category == null || category.isBlank() ? "RANDOM" : category);
        exam.setTotalCount(n);
        exam.setTotalScore(n * 10);
        exam.setStartedAt(LocalDateTime.now());
        examMapper.insert(exam);

        // 将本次考题持久化到答题记录（answer 为空，待交卷）
        for (InterviewQuestion q : selected) {
            UserAnswerRecord rec = new UserAnswerRecord();
            rec.setExamRecordId(exam.getId());
            rec.setUserId(userId);
            rec.setQuestionId(q.getId());
            rec.setIsCorrect(0);
            rec.setScore(0);
            answerMapper.insert(rec);
        }
        return exam;
    }

    @Transactional
    public ExamDetailResponse submitExam(Long userId, Long examRecordId, List<ExamSubmitRequest.AnswerItem> answers) {
        ExamRecord exam = examMapper.selectById(examRecordId);
        if (exam == null || !exam.getUserId().equals(userId)) {
            throw BusinessException.notFound("考试记录不存在");
        }
        if (exam.getEndedAt() != null) {
            throw new BusinessException("该考试已交卷");
        }
        List<UserAnswerRecord> records = answerMapper.selectList(
                new LambdaQueryWrapper<UserAnswerRecord>().eq(UserAnswerRecord::getExamRecordId, examRecordId));
        int correct = 0;
        int total = 0;
        for (UserAnswerRecord rec : records) {
            InterviewQuestion q = questionMapper.selectById(rec.getQuestionId());
            if (q == null) {
                continue;
            }
            total++;
            String userAnswer = findAnswer(answers, rec.getQuestionId());
            boolean isCorrect = grade(q, userAnswer);
            rec.setUserAnswer(userAnswer);
            rec.setIsCorrect(isCorrect ? 1 : 0);
            rec.setScore(isCorrect ? 10 : 0);
            answerMapper.updateById(rec);
            if (isCorrect) {
                correct++;
            } else {
                saveError(userId, q, userAnswer);
            }
        }
        exam.setCorrectCount(correct);
        exam.setTotalCount(total);
        exam.setScore(correct * 10);
        exam.setEndedAt(LocalDateTime.now());
        exam.setDurationSeconds((int) Duration.between(exam.getStartedAt(), exam.getEndedAt()).getSeconds());
        examMapper.updateById(exam);
        return detail(userId, examRecordId);
    }

    private void saveError(Long userId, InterviewQuestion q, String wrongAnswer) {
        UserErrorRecord err = new UserErrorRecord();
        err.setUserId(userId);
        err.setQuestionId(q.getId());
        err.setQuestionType(q.getType());
        err.setWrongAnswer(wrongAnswer);
        err.setCorrectAnswer(q.getAnswer());
        err.setReviewCount(0);
        errorMapper.insert(err);
    }

    public List<ExamRecord> myExams(Long userId) {
        return examMapper.selectList(new LambdaQueryWrapper<ExamRecord>()
                .eq(ExamRecord::getUserId, userId).orderByDesc(ExamRecord::getId));
    }

    public List<PaperQuestion> paperQuestions(Long userId, Long examRecordId) {
        ExamRecord exam = examMapper.selectById(examRecordId);
        if (exam == null || !exam.getUserId().equals(userId)) {
            throw BusinessException.notFound("考试记录不存在");
        }
        if (exam.getEndedAt() != null) {
            throw new BusinessException("该考试已交卷");
        }
        List<UserAnswerRecord> records = answerMapper.selectList(
                new LambdaQueryWrapper<UserAnswerRecord>().eq(UserAnswerRecord::getExamRecordId, examRecordId)
                        .orderByAsc(UserAnswerRecord::getId));
        List<PaperQuestion> paper = new ArrayList<>();
        for (UserAnswerRecord rec : records) {
            InterviewQuestion q = questionMapper.selectById(rec.getQuestionId());
            if (q == null) {
                continue;
            }
            paper.add(new PaperQuestion(q.getId(), q.getType(), q.getQuestion(), q.getOptions()));
        }
        return paper;
    }

    public ExamDetailResponse detail(Long userId, Long examRecordId) {
        ExamRecord exam = examMapper.selectById(examRecordId);
        if (exam == null || !exam.getUserId().equals(userId)) {
            throw BusinessException.notFound("考试记录不存在");
        }
        List<UserAnswerRecord> records = answerMapper.selectList(
                new LambdaQueryWrapper<UserAnswerRecord>().eq(UserAnswerRecord::getExamRecordId, examRecordId)
                        .orderByAsc(UserAnswerRecord::getId));
        List<ExamDetailResponse.AnswerDetail> details = new ArrayList<>();
        for (UserAnswerRecord rec : records) {
            InterviewQuestion q = questionMapper.selectById(rec.getQuestionId());
            if (q == null) {
                continue;
            }
            details.add(new ExamDetailResponse.AnswerDetail(q.getId(), q.getQuestion(), q.getOptions(),
                    rec.getUserAnswer(), q.getAnswer(), rec.getIsCorrect() != null && rec.getIsCorrect() == 1,
                    q.getAnalysis()));
        }
        return new ExamDetailResponse(exam, details);
    }

    public List<UserErrorRecord> errorBook(Long userId) {
        return errorMapper.selectList(new LambdaQueryWrapper<UserErrorRecord>()
                .eq(UserErrorRecord::getUserId, userId).orderByDesc(UserErrorRecord::getId));
    }

    private String findAnswer(List<ExamSubmitRequest.AnswerItem> answers, Long questionId) {
        if (answers == null) {
            return "";
        }
        return answers.stream()
                .filter(a -> questionId.equals(a.questionId()))
                .map(ExamSubmitRequest.AnswerItem::answer)
                .findFirst().orElse("");
    }

    /** 判分：SINGLE/JUDGE 精确匹配，MULTIPLE 集合匹配，SHORT 关键词匹配。 */
    private boolean grade(InterviewQuestion q, String userAnswer) {
        if (userAnswer == null) {
            return false;
        }
        String type = q.getType() == null ? "SINGLE" : q.getType();
        String ua = userAnswer.trim();
        String expected = q.getAnswer() == null ? "" : q.getAnswer().trim();
        return switch (type) {
            case "MULTIPLE" -> {
                Set<String> u = splitLetters(ua);
                Set<String> e = splitLetters(expected);
                yield !u.isEmpty() && u.equals(e);
            }
            case "JUDGE" -> ua.equals(expected);
            case "SHORT" -> keywordMatch(ua, expected);
            default -> ua.equalsIgnoreCase(expected);
        };
    }

    private Set<String> splitLetters(String s) {
        return Arrays.stream(s.split("[,\\s，、]+"))
                .map(String::trim)
                .filter(x -> !x.isEmpty())
                .map(String::toUpperCase)
                .collect(Collectors.toSet());
    }

    /** 简答题：提取正确要点关键词，命中过半即判对。 */
    private boolean keywordMatch(String userAnswer, String expected) {
        if (userAnswer.isBlank()) {
            return false;
        }
        String norm = expected.replaceAll("[，。；、：,.\\s]", "");
        if (norm.isEmpty()) {
            return false;
        }
        // 抽取 2~6 字的关键词（简单滑动窗口），命中至少 2 个即判对
        Set<String> keys = new HashSet<>();
        for (int i = 0; i < norm.length(); i++) {
            for (int len = 2; len <= 6 && i + len <= norm.length(); len++) {
                keys.add(norm.substring(i, len));
            }
        }
        long hit = keys.stream().filter(userAnswer::contains).count();
        return hit >= 2;
    }
}
