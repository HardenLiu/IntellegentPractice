package com.medops.module.knowledge;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.medops.common.exception.BusinessException;
import com.medops.common.result.PageResult;
import com.medops.entity.KnowledgePoint;
import com.medops.entity.LearningModule;
import com.medops.mapper.KnowledgePointMapper;
import com.medops.mapper.LearningModuleMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * 知识点服务。
 */
@Service
@RequiredArgsConstructor
public class KnowledgeService {

    private final KnowledgePointMapper knowledgePointMapper;
    private final LearningModuleMapper learningModuleMapper;

    public List<String> listCategories() {
        return List.of("LINUX", "NETWORK", "DATABASE", "JAVA", "DOCKER", "MEDICAL", "SECURITY");
    }

    public PageResult<KnowledgePoint> pagePoints(Long moduleId, String category, int page, int size) {
        LambdaQueryWrapper<KnowledgePoint> qw = new LambdaQueryWrapper<>();
        if (moduleId != null) {
            qw.eq(KnowledgePoint::getModuleId, moduleId);
        }
        if (category != null && !category.isBlank()) {
            qw.eq(KnowledgePoint::getCategory, category);
        }
        qw.orderByAsc(KnowledgePoint::getSortOrder);
        Page<KnowledgePoint> p = knowledgePointMapper.selectPage(new Page<>(page, size), qw);
        return PageResult.of(p);
    }

    public KnowledgePoint getPoint(Long id) {
        KnowledgePoint point = knowledgePointMapper.selectById(id);
        if (point == null) {
            throw BusinessException.notFound("知识点不存在");
        }
        return point;
    }

    public List<KnowledgePoint> listByModule(Long moduleId) {
        LearningModule module = learningModuleMapper.selectById(moduleId);
        if (module == null) {
            throw BusinessException.notFound("学习模块不存在");
        }
        return knowledgePointMapper.selectList(
                new LambdaQueryWrapper<KnowledgePoint>()
                        .eq(KnowledgePoint::getModuleId, moduleId)
                        .orderByAsc(KnowledgePoint::getSortOrder));
    }
}
