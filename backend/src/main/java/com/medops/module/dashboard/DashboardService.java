package com.medops.module.dashboard;

import com.medops.common.security.SecurityUtils;
import com.medops.entity.LearningModule;
import com.medops.entity.LearningPath;
import com.medops.entity.SysUser;
import com.medops.mapper.SysUserMapper;
import com.medops.module.learning.LearningService;
import com.medops.module.learning.PathProgress;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;

/**
 * 学习首页聚合服务。
 */
@Service
@RequiredArgsConstructor
public class DashboardService {

    private final LearningService learningService;
    private final SysUserMapper sysUserMapper;

    public DashboardResponse dashboard() {
        Long userId = SecurityUtils.getCurrentUserId();
        SysUser user = sysUserMapper.selectById(userId);

        List<PathProgress> paths = learningService.listProgress(userId);
        int totalModules = paths.stream().mapToInt(PathProgress::getTotalModules).sum();
        int completedModules = paths.stream().mapToInt(PathProgress::getCompletedModules).sum();

        DashboardResponse resp = new DashboardResponse();
        resp.setUserId(userId);
        resp.setNickname(user == null ? "" : user.getNickname());
        resp.setRole(user == null ? "STUDENT" : user.getRole());
        resp.setTotalModules(totalModules);
        resp.setCompletedModules(completedModules);
        resp.setOverallPercent(totalModules == 0 ? 0 : completedModules * 100 / totalModules);
        resp.setPaths(paths);
        resp.setAbilities(buildAbilities(paths));
        resp.setPendingModules(buildPending(paths));
        resp.setHospitalSystems(buildHospitalSystems());
        resp.setSuggestions(buildSuggestions(paths, completedModules, totalModules));
        return resp;
    }

    private List<AbilityScore> buildAbilities(List<PathProgress> paths) {
        List<AbilityScore> abilities = new ArrayList<>();
        for (PathProgress p : paths) {
            abilities.add(new AbilityScore(p.getCode().toUpperCase(),
                    p.getPathName(), p.getProgressPercent()));
        }
        // 尚无对应路线的维度，Phase5/6 由故障演练与监控产生
        abilities.add(new AbilityScore("MONITORING", "监控运维", 0));
        abilities.add(new AbilityScore("FAULT", "故障应急", 0));
        return abilities;
    }

    private List<PendingModule> buildPending(List<PathProgress> paths) {
        List<PendingModule> pending = new ArrayList<>();
        for (PathProgress p : paths) {
            if (p.getCompletedModules() >= p.getTotalModules()) {
                continue;
            }
            List<LearningModule> modules = learningService.listModules(p.getPathId());
            for (LearningModule m : modules) {
                if (m.getSortOrder() <= p.getCompletedModules()) {
                    continue;
                }
                pending.add(new PendingModule(m.getId(), m.getName(), p.getPathName(), p.getCode()));
                if (pending.size() >= 5) {
                    return pending;
                }
            }
        }
        return pending;
    }

    private List<HospitalSystem> buildHospitalSystems() {
        // Phase1 模拟快照；Phase4 接入真实拓扑与 Phase6 监控数据
        return List.of(
                new HospitalSystem("HIS", "医院信息系统 HIS", "RUNNING", true),
                new HospitalSystem("EMR", "电子病历 EMR", "RUNNING", true),
                new HospitalSystem("LIS", "检验信息系统 LIS", "RUNNING", true),
                new HospitalSystem("PACS", "医学影像 PACS", "RUNNING", true),
                new HospitalSystem("RIS", "放射信息系统 RIS", "RUNNING", true),
                new HospitalSystem("DB", "核心数据库 MySQL", "RUNNING", true)
        );
    }

    private List<String> buildSuggestions(List<PathProgress> paths, int completedModules, int totalModules) {
        List<String> suggestions = new ArrayList<>();
        if (completedModules == 0) {
            suggestions.add("欢迎开始学习，建议从「Linux 系统运维基础」路线起步，掌握命令行基础。");
        } else if (completedModules < totalModules) {
            suggestions.add("继续完成当前路线中未完成的模块，保持连续学习习惯。");
        }
        suggestions.add("完成知识点学习后，可在「故障模拟中心」进行实战演练，检验排障能力。");
        suggestions.add("定期回顾错题记录，巩固薄弱模块。");
        return suggestions;
    }
}
