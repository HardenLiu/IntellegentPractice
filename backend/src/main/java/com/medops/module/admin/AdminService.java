package com.medops.module.admin;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.medops.common.exception.BusinessException;
import com.medops.common.result.PageResult;
import com.medops.common.security.SecurityUtils;
import com.medops.entity.InterviewQuestion;
import com.medops.entity.KnowledgePoint;
import com.medops.entity.MonitoringAlert;
import com.medops.entity.MonitoringAlertRule;
import com.medops.entity.OperationLog;
import com.medops.entity.SimulationScenario;
import com.medops.entity.SysUser;
import com.medops.mapper.ExamRecordMapper;
import com.medops.mapper.InterviewQuestionMapper;
import com.medops.mapper.KnowledgePointMapper;
import com.medops.mapper.LabTaskMapper;
import com.medops.mapper.MonitoringAlertMapper;
import com.medops.mapper.MonitoringAlertRuleMapper;
import com.medops.mapper.OperationLogMapper;
import com.medops.mapper.SimulationScenarioMapper;
import com.medops.mapper.SysUserMapper;
import com.medops.mapper.TicketMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * 后台管理服务：平台统计、用户/知识/面试题/故障场景/告警规则管理与审计。
 */
@Service
@RequiredArgsConstructor
public class AdminService {

    private final SysUserMapper userMapper;
    private final KnowledgePointMapper knowledgeMapper;
    private final InterviewQuestionMapper questionMapper;
    private final SimulationScenarioMapper scenarioMapper;
    private final MonitoringAlertRuleMapper ruleMapper;
    private final MonitoringAlertMapper alertMapper;
    private final LabTaskMapper labTaskMapper;
    private final ExamRecordMapper examMapper;
    private final TicketMapper ticketMapper;
    private final OperationLogMapper logMapper;

    public AdminStats stats() {
        long userCount = userMapper.selectCount(null);
        long studentCount = userMapper.selectCount(new LambdaQueryWrapper<SysUser>().eq(SysUser::getRole, "STUDENT"));
        long adminCount = userMapper.selectCount(new LambdaQueryWrapper<SysUser>().eq(SysUser::getRole, "ADMIN"));
        long knowledgeCount = knowledgeMapper.selectCount(null);
        long labTaskCount = labTaskMapper.selectCount(null);
        long examCount = examMapper.selectCount(null);
        long ticketCount = ticketMapper.selectCount(null);
        long activeAlertCount = alertMapper.selectCount(
                new LambdaQueryWrapper<MonitoringAlert>().eq(MonitoringAlert::getStatus, "FIRING"));
        Map<String, Long> examsByType = examMapper.selectList(null).stream()
                .collect(Collectors.groupingBy(e -> e.getExamType() == null ? "UNKNOWN" : e.getExamType(), Collectors.counting()));
        return new AdminStats(userCount, studentCount, adminCount, knowledgeCount, labTaskCount,
                examCount, ticketCount, activeAlertCount, examsByType);
    }

    // ---------------- 用户管理 ----------------

    public PageResult<SysUser> users(int page, int size, String role) {
        LambdaQueryWrapper<SysUser> qw = new LambdaQueryWrapper<>();
        if (role != null && !role.isBlank()) {
            qw.eq(SysUser::getRole, role);
        }
        qw.orderByAsc(SysUser::getId);
        PageResult<SysUser> r = PageResult.of(userMapper.selectPage(
                new com.baomidou.mybatisplus.extension.plugins.pagination.Page<>(page, size), qw));
        r.getRecords().forEach(u -> u.setPassword(null));
        return r;
    }

    @Transactional
    public SysUser updateUser(Long id, UserUpdateRequest request) {
        SysUser user = userMapper.selectById(id);
        if (user == null) {
            throw BusinessException.notFound("用户不存在");
        }
        if (request.status() != null) {
            user.setStatus(request.status());
        }
        if (request.role() != null && !request.role().isBlank()) {
            user.setRole(request.role());
        }
        userMapper.updateById(user);
        audit("用户管理", "更新用户", "用户 " + user.getUsername() + " 状态/角色调整");
        user.setPassword(null);
        return user;
    }

    // ---------------- 知识点管理 ----------------

    @Transactional
    public KnowledgePoint saveKnowledge(KnowledgePoint point) {
        if (point.getId() == null) {
            knowledgeMapper.insert(point);
            audit("知识库", "新增知识点", point.getTitle());
        } else {
            knowledgeMapper.updateById(point);
            audit("知识库", "更新知识点", point.getTitle());
        }
        return point;
    }

    @Transactional
    public void deleteKnowledge(Long id) {
        knowledgeMapper.deleteById(id);
        audit("知识库", "删除知识点", "id=" + id);
    }

    // ---------------- 面试题管理 ----------------

    @Transactional
    public InterviewQuestion saveQuestion(InterviewQuestion q) {
        if (q.getId() == null) {
            questionMapper.insert(q);
            audit("面试题库", "新增题目", q.getQuestion());
        } else {
            questionMapper.updateById(q);
            audit("面试题库", "更新题目", q.getQuestion());
        }
        return q;
    }

    @Transactional
    public void deleteQuestion(Long id) {
        questionMapper.deleteById(id);
        audit("面试题库", "删除题目", "id=" + id);
    }

    // ---------------- 故障场景管理 ----------------

    public List<SimulationScenario> scenarios() {
        return scenarioMapper.selectList(new LambdaQueryWrapper<SimulationScenario>().orderByAsc(SimulationScenario::getId));
    }

    @Transactional
    public SimulationScenario saveScenario(SimulationScenario s) {
        if (s.getId() == null) {
            scenarioMapper.insert(s);
            audit("故障场景", "新增场景", s.getName());
        } else {
            scenarioMapper.updateById(s);
            audit("故障场景", "更新场景", s.getName());
        }
        return s;
    }

    @Transactional
    public void deleteScenario(Long id) {
        scenarioMapper.deleteById(id);
        audit("故障场景", "删除场景", "id=" + id);
    }

    // ---------------- 告警规则管理 ----------------

    public List<MonitoringAlertRule> rules() {
        return ruleMapper.selectList(new LambdaQueryWrapper<MonitoringAlertRule>().orderByAsc(MonitoringAlertRule::getId));
    }

    @Transactional
    public MonitoringAlertRule saveRule(MonitoringAlertRule r) {
        if (r.getId() == null) {
            ruleMapper.insert(r);
            audit("监控告警", "新增规则", r.getName());
        } else {
            ruleMapper.updateById(r);
            audit("监控告警", "更新规则", r.getName());
        }
        return r;
    }

    @Transactional
    public void deleteRule(Long id) {
        ruleMapper.deleteById(id);
        audit("监控告警", "删除规则", "id=" + id);
    }

    // ---------------- 审计日志 ----------------

    public PageResult<OperationLog> auditLogs(int page, int size, String module) {
        LambdaQueryWrapper<OperationLog> qw = new LambdaQueryWrapper<>();
        if (module != null && !module.isBlank()) {
            qw.eq(OperationLog::getModule, module);
        }
        qw.orderByDesc(OperationLog::getId);
        return PageResult.of(logMapper.selectPage(
                new com.baomidou.mybatisplus.extension.plugins.pagination.Page<>(page, size), qw));
    }

    private void audit(String module, String action, String detail) {
        OperationLog log = new OperationLog();
        log.setUserId(SecurityUtils.getCurrentUserIdOrNull());
        log.setUsername(SecurityUtils.getCurrentUser().getUsername());
        log.setModule(module);
        log.setAction(action);
        log.setDetail(detail);
        logMapper.insert(log);
    }
}
