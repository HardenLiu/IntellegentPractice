package com.medops.module.assessment;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.medops.entity.ExamRecord;
import com.medops.entity.LabEnvironment;
import com.medops.entity.LabSession;
import com.medops.entity.LearningPath;
import com.medops.entity.UserLearningProgress;
import com.medops.mapper.ExamRecordMapper;
import com.medops.mapper.LabEnvironmentMapper;
import com.medops.mapper.LabSessionMapper;
import com.medops.mapper.LearningPathMapper;
import com.medops.mapper.UserLearningProgressMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * 能力评估服务：综合实验、考试与学习进度，生成多维能力雷达图与建议。
 */
@Service
@RequiredArgsConstructor
public class AssessmentService {

    private static final Map<String, String> ENV_TYPE_TO_DIM = Map.of(
            "LINUX", "LINUX", "NETWORK", "NETWORK", "MYSQL", "DATABASE",
            "JAVA", "JAVA", "DOCKER", "DOCKER", "HOSPITAL", "MEDICAL");
    private static final Map<String, String> EXAM_TYPE_TO_DIM = Map.of(
            "LINUX", "LINUX", "NETWORK", "NETWORK", "MYSQL", "DATABASE",
            "DATABASE", "DATABASE", "JAVA", "JAVA", "DOCKER", "DOCKER", "MEDICAL", "MEDICAL");

    private final LabSessionMapper sessionMapper;
    private final LabEnvironmentMapper environmentMapper;
    private final ExamRecordMapper examMapper;
    private final UserLearningProgressMapper progressMapper;
    private final LearningPathMapper pathMapper;

    public AbilityReport getReport(Long userId) {
        List<LearningPath> paths = pathMapper.selectList(
                new LambdaQueryWrapper<LearningPath>().eq(LearningPath::getStatus, 1)
                        .orderByAsc(LearningPath::getSortOrder));

        Map<Long, String> envTypeById = environmentMapper.selectList(null).stream()
                .collect(Collectors.toMap(LabEnvironment::getId, LabEnvironment::getType));

        // 实验室得分（按维度聚合）
        List<LabSession> sessions = sessionMapper.selectList(
                new LambdaQueryWrapper<LabSession>()
                        .eq(LabSession::getUserId, userId)
                        .eq(LabSession::getStatus, "COMPLETED"));
        Map<String, List<Integer>> labByDim = new HashMap<>();
        for (LabSession s : sessions) {
            String type = envTypeById.getOrDefault(s.getEnvironmentId(), "");
            String dim = ENV_TYPE_TO_DIM.getOrDefault(type, null);
            if (dim != null && s.getScore() != null) {
                labByDim.computeIfAbsent(dim, k -> new ArrayList<>())
                        .add(normalizeLab(s.getScore()));
            }
        }

        // 考试成绩（按维度聚合）
        List<ExamRecord> exams = examMapper.selectList(
                new LambdaQueryWrapper<ExamRecord>().eq(ExamRecord::getUserId, userId));
        Map<String, List<Integer>> examByDim = new HashMap<>();
        for (ExamRecord e : exams) {
            String dim = EXAM_TYPE_TO_DIM.getOrDefault(e.getExamType(), null);
            if (dim != null && e.getTotalScore() != null && e.getTotalScore() > 0) {
                examByDim.computeIfAbsent(dim, k -> new ArrayList<>())
                        .add((int) Math.round(e.getScore() * 100.0 / e.getTotalScore()));
            }
        }

        // 学习进度（按路径类别聚合）
        List<UserLearningProgress> progresses = progressMapper.selectList(
                new LambdaQueryWrapper<UserLearningProgress>().eq(UserLearningProgress::getUserId, userId));
        Map<String, List<Integer>> progressByDim = new HashMap<>();
        for (UserLearningProgress p : progresses) {
            String dim = pathCategory(paths, p.getPathId());
            if (dim != null && p.getProgressPercent() != null) {
                progressByDim.computeIfAbsent(dim, k -> new ArrayList<>()).add(p.getProgressPercent());
            }
        }

        List<AbilityDimension> dimensions = new ArrayList<>();
        int totalWeighted = 0;
        int weightSum = 0;
        for (LearningPath path : paths) {
            String dim = path.getCategory();
            int score = dimensionScore(labByDim.get(dim), examByDim.get(dim), progressByDim.get(dim));
            dimensions.add(new AbilityDimension(dim, path.getName(), score));
            totalWeighted += score;
            weightSum++;
        }
        int overall = weightSum == 0 ? 0 : totalWeighted / weightSum;

        int labCount = sessions.size();
        int labAvg = labCount == 0 ? 0 : sessions.stream().mapToInt(s -> normalizeLab(s.getScore())).sum() / labCount;
        int examCount = exams.size();
        int examAvg = examCount == 0 ? 0 : (int) exams.stream()
                .filter(e -> e.getTotalScore() != null && e.getTotalScore() > 0)
                .mapToInt(e -> (int) Math.round(e.getScore() * 100.0 / e.getTotalScore()))
                .average().orElse(0);

        return new AbilityReport(overall, dimensions, labCount, labAvg, examCount, examAvg,
                buildSuggestions(dimensions));
    }

    private static int normalizeLab(Integer score) {
        if (score == null) {
            return 0;
        }
        return Math.min(100, Math.round(score / 2.0f));
    }

    private static String pathCategory(List<LearningPath> paths, Long pathId) {
        return paths.stream().filter(p -> p.getId().equals(pathId)).map(LearningPath::getCategory).findFirst().orElse(null);
    }

    private static int dimensionScore(List<Integer> lab, List<Integer> exam, List<Integer> progress) {
        double total = 0;
        double weight = 0;
        if (lab != null && !lab.isEmpty()) {
            total += lab.stream().mapToInt(Integer::intValue).average().orElse(0) * 0.5;
            weight += 0.5;
        }
        if (exam != null && !exam.isEmpty()) {
            total += exam.stream().mapToInt(Integer::intValue).average().orElse(0) * 0.3;
            weight += 0.3;
        }
        if (progress != null && !progress.isEmpty()) {
            total += progress.stream().mapToInt(Integer::intValue).average().orElse(0) * 0.2;
            weight += 0.2;
        }
        return weight == 0 ? 0 : (int) Math.round(total / weight);
    }

    private static List<String> buildSuggestions(List<AbilityDimension> dimensions) {
        List<String> suggestions = new ArrayList<>();
        if (dimensions.isEmpty()) {
            suggestions.add("完成实验与考试后，系统将生成个性化能力评估与提升建议。");
            return suggestions;
        }
        AbilityDimension weakest = dimensions.stream().min((a, b) -> Integer.compare(a.score(), b.score())).orElse(null);
        AbilityDimension strongest = dimensions.stream().max((a, b) -> Integer.compare(a.score(), b.score())).orElse(null);
        if (weakest != null && weakest.score() < 60) {
            suggestions.add("「" + weakest.name() + "」能力较弱（" + weakest.score() + " 分），建议优先完成对应实验与面试题训练。");
        }
        if (strongest != null && strongest.score() >= 80) {
            suggestions.add("「" + strongest.name() + "」掌握良好（" + strongest.score() + " 分），可挑战更高难度的故障演练。");
        }
        if (suggestions.isEmpty()) {
            suggestions.add("各项能力均衡发展，继续保持并挑战进阶实验。");
        }
        return suggestions;
    }
}
