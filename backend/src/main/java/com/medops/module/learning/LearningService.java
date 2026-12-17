package com.medops.module.learning;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.medops.common.exception.BusinessException;
import com.medops.entity.KnowledgePoint;
import com.medops.entity.LearningModule;
import com.medops.entity.LearningPath;
import com.medops.entity.UserLearningProgress;
import com.medops.mapper.KnowledgePointMapper;
import com.medops.mapper.LearningModuleMapper;
import com.medops.mapper.LearningPathMapper;
import com.medops.mapper.UserLearningProgressMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 学习路线与进度服务。
 */
@Service
@RequiredArgsConstructor
public class LearningService {

    private static final String STATUS_COMPLETED = "COMPLETED";
    private static final String STATUS_IN_PROGRESS = "IN_PROGRESS";
    private static final String STATUS_NOT_STARTED = "NOT_STARTED";

    private final LearningPathMapper learningPathMapper;
    private final LearningModuleMapper learningModuleMapper;
    private final KnowledgePointMapper knowledgePointMapper;
    private final UserLearningProgressMapper progressMapper;

    public List<LearningPath> listPaths() {
        return learningPathMapper.selectList(
                new LambdaQueryWrapper<LearningPath>()
                        .eq(LearningPath::getStatus, 1)
                        .orderByAsc(LearningPath::getSortOrder));
    }

    public List<LearningModule> listModules(Long pathId) {
        return learningModuleMapper.selectList(
                new LambdaQueryWrapper<LearningModule>()
                        .eq(LearningModule::getPathId, pathId)
                        .orderByAsc(LearningModule::getSortOrder));
    }

    public PathDetailResponse getPathDetail(Long pathId, Long userId) {
        LearningPath path = learningPathMapper.selectById(pathId);
        if (path == null) {
            throw BusinessException.notFound("学习路线不存在");
        }
        List<LearningModule> modules = learningModuleMapper.selectList(
                new LambdaQueryWrapper<LearningModule>()
                        .eq(LearningModule::getPathId, pathId)
                        .orderByAsc(LearningModule::getSortOrder));

        Set<Long> moduleIds = modules.stream().map(LearningModule::getId).collect(Collectors.toSet());
        Map<Long, List<KnowledgePoint>> pointsByModule = moduleIds.isEmpty() ? Map.of()
                : knowledgePointMapper.selectList(
                        new LambdaQueryWrapper<KnowledgePoint>()
                                .in(KnowledgePoint::getModuleId, moduleIds))
                .stream().collect(Collectors.groupingBy(KnowledgePoint::getModuleId));

        // 已完成的模块与知识点
        List<UserLearningProgress> progress = userId == null ? List.of()
                : progressMapper.selectList(
                        new LambdaQueryWrapper<UserLearningProgress>()
                                .eq(UserLearningProgress::getUserId, userId)
                                .eq(UserLearningProgress::getPathId, pathId)
                                .eq(UserLearningProgress::getStatus, STATUS_COMPLETED));
        final Set<Long> completedModules = progress.stream()
                .filter(p -> p.getKnowledgePointId() == null && p.getModuleId() != null)
                .map(UserLearningProgress::getModuleId).collect(Collectors.toSet());
        final Set<Long> completedPoints = progress.stream()
                .filter(p -> p.getKnowledgePointId() != null)
                .map(UserLearningProgress::getKnowledgePointId).collect(Collectors.toSet());

        List<ModuleWithProgress> moduleViews = new ArrayList<>();
        int completedCount = 0;
        for (LearningModule module : modules) {
            ModuleWithProgress mw = new ModuleWithProgress();
            mw.setModule(module);
            List<KnowledgePoint> points = pointsByModule.getOrDefault(module.getId(), List.of());
            mw.setKnowledgePointCount(points.size());
            int donePoints = (int) points.stream()
                    .filter(p -> completedPoints.contains(p.getId())).count();
            mw.setCompletedKnowledgePointCount(donePoints);
            boolean moduleDone = completedModules.contains(module.getId());
            if (moduleDone) {
                mw.setStatus(STATUS_COMPLETED);
                mw.setProgressPercent(100);
                completedCount++;
            } else if (donePoints > 0) {
                mw.setStatus(STATUS_IN_PROGRESS);
                mw.setProgressPercent(points.isEmpty() ? 0 : donePoints * 100 / points.size());
            } else {
                mw.setStatus(STATUS_NOT_STARTED);
                mw.setProgressPercent(0);
            }
            moduleViews.add(mw);
        }

        PathDetailResponse resp = new PathDetailResponse();
        resp.setPath(path);
        resp.setModules(moduleViews);
        resp.setTotalModules(modules.size());
        resp.setCompletedModules(completedCount);
        resp.setProgressPercent(modules.isEmpty() ? 0 : completedCount * 100 / modules.size());
        return resp;
    }

    public List<PathProgress> listProgress(Long userId) {
        List<LearningPath> paths = listPaths();
        List<PathProgress> result = new ArrayList<>();
        for (LearningPath path : paths) {
            List<LearningModule> modules = learningModuleMapper.selectList(
                    new LambdaQueryWrapper<LearningModule>()
                            .eq(LearningModule::getPathId, path.getId()));
            int completed = 0;
            if (!modules.isEmpty()) {
                List<UserLearningProgress> progress = progressMapper.selectList(
                        new LambdaQueryWrapper<UserLearningProgress>()
                                .eq(UserLearningProgress::getUserId, userId)
                                .eq(UserLearningProgress::getPathId, path.getId())
                                .eq(UserLearningProgress::getStatus, STATUS_COMPLETED)
                                .isNull(UserLearningProgress::getKnowledgePointId));
                Set<Long> doneModuleIds = progress.stream()
                        .map(UserLearningProgress::getModuleId).collect(Collectors.toSet());
                completed = (int) modules.stream()
                        .filter(m -> doneModuleIds.contains(m.getId())).count();
            }
            PathProgress pp = new PathProgress();
            pp.setPathId(path.getId());
            pp.setPathName(path.getName());
            pp.setCode(path.getCode());
            pp.setCategory(path.getCategory());
            pp.setIcon(path.getIcon());
            pp.setTotalModules(modules.size());
            pp.setCompletedModules(completed);
            pp.setProgressPercent(modules.isEmpty() ? 0 : completed * 100 / modules.size());
            result.add(pp);
        }
        return result;
    }

    @Transactional
    public void completeModule(Long userId, Long moduleId) {
        LearningModule module = learningModuleMapper.selectById(moduleId);
        if (module == null) {
            throw BusinessException.notFound("学习模块不存在");
        }
        upsertProgress(userId, module.getPathId(), moduleId, null);
        // 同时将该模块下所有知识点标记完成
        List<KnowledgePoint> points = knowledgePointMapper.selectList(
                new LambdaQueryWrapper<KnowledgePoint>().eq(KnowledgePoint::getModuleId, moduleId));
        for (KnowledgePoint point : points) {
            upsertProgress(userId, module.getPathId(), moduleId, point.getId());
        }
    }

    @Transactional
    public void completeKnowledgePoint(Long userId, Long pointId) {
        KnowledgePoint point = knowledgePointMapper.selectById(pointId);
        if (point == null) {
            throw BusinessException.notFound("知识点不存在");
        }
        LearningModule module = learningModuleMapper.selectById(point.getModuleId());
        if (module == null) {
            throw BusinessException.notFound("所属模块不存在");
        }
        upsertProgress(userId, module.getPathId(), module.getId(), pointId);

        // 若模块下所有知识点都已完成，则模块自动完成
        List<KnowledgePoint> points = knowledgePointMapper.selectList(
                new LambdaQueryWrapper<KnowledgePoint>().eq(KnowledgePoint::getModuleId, module.getId()));
        long donePoints = points.stream()
                .filter(p -> hasCompleted(userId, module.getPathId(), module.getId(), p.getId()))
                .count();
        if (!points.isEmpty() && donePoints >= points.size()) {
            upsertProgress(userId, module.getPathId(), module.getId(), null);
        }
    }

    private boolean hasCompleted(Long userId, Long pathId, Long moduleId, Long pointId) {
        return progressMapper.selectCount(
                new LambdaQueryWrapper<UserLearningProgress>()
                        .eq(UserLearningProgress::getUserId, userId)
                        .eq(UserLearningProgress::getPathId, pathId)
                        .eq(UserLearningProgress::getModuleId, moduleId)
                        .eq(UserLearningProgress::getKnowledgePointId, pointId)
                        .eq(UserLearningProgress::getStatus, STATUS_COMPLETED)) > 0;
    }

    private void upsertProgress(Long userId, Long pathId, Long moduleId, Long pointId) {
        LambdaQueryWrapper<UserLearningProgress> qw = new LambdaQueryWrapper<UserLearningProgress>()
                .eq(UserLearningProgress::getUserId, userId)
                .eq(UserLearningProgress::getPathId, pathId)
                .eq(UserLearningProgress::getModuleId, moduleId);
        if (pointId == null) {
            qw.isNull(UserLearningProgress::getKnowledgePointId);
        } else {
            qw.eq(UserLearningProgress::getKnowledgePointId, pointId);
        }
        UserLearningProgress existing = progressMapper.selectOne(qw.last("LIMIT 1"));
        LocalDateTime now = LocalDateTime.now();
        if (existing != null) {
            existing.setStatus(STATUS_COMPLETED);
            existing.setProgressPercent(100);
            existing.setCompletedAt(now);
            existing.setLastLearnedAt(now);
            progressMapper.updateById(existing);
        } else {
            UserLearningProgress p = new UserLearningProgress();
            p.setUserId(userId);
            p.setPathId(pathId);
            p.setModuleId(moduleId);
            p.setKnowledgePointId(pointId);
            p.setStatus(STATUS_COMPLETED);
            p.setProgressPercent(100);
            p.setCompletedAt(now);
            p.setLastLearnedAt(now);
            progressMapper.insert(p);
        }
    }
}
