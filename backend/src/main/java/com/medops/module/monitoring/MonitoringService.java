package com.medops.module.monitoring;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.medops.entity.MonitoringAlert;
import com.medops.entity.MonitoringAlertRule;
import com.medops.mapper.MonitoringAlertMapper;
import com.medops.mapper.MonitoringAlertRuleMapper;
import com.medops.module.lab.sim.SimulatedSystem;
import com.medops.module.lab.sim.VirtualServiceManager;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * 监控中心服务：基于虚拟医院状态评估告警规则，生成告警记录。
 */
@Service
@RequiredArgsConstructor
public class MonitoringService {

    private final HospitalStateProvider stateProvider;
    private final MonitoringAlertRuleMapper ruleMapper;
    private final MonitoringAlertMapper alertMapper;

    public MonitoringOverview overview(Long userId) {
        SimulatedSystem state = stateProvider.getHospitalState(userId);
        double memPct = state.memTotalMb() > 0 ? state.memUsedMb() * 100.0 / state.memTotalMb() : 0;
        double diskPct = state.diskTotalMb() > 0 ? state.diskUsedMb() * 100.0 / state.diskTotalMb() : 0;
        List<MonitoringOverview.ServiceInfo> services = new ArrayList<>();
        for (VirtualServiceManager.ServiceState st : state.getServices().list()) {
            services.add(new MonitoringOverview.ServiceInfo(st.getName(), st.getDescription(),
                    st.isRunning(), state.serviceHealth(st.getName()), new ArrayList<>(st.getPorts())));
        }
        int activeAlerts = alertMapper.selectCount(
                new LambdaQueryWrapper<MonitoringAlert>().eq(MonitoringAlert::getStatus, "FIRING")).intValue();
        return new MonitoringOverview(state.hostname(), state.primaryIp(), "Ubuntu Server 24.04",
                state.getResources().getCpuCount(), round1(state.cpuUsagePercent()),
                state.memTotalMb(), state.memUsedMb(), state.diskTotalMb(), state.diskUsedMb(),
                activeAlerts, true, services);
    }

    public List<MonitoringAlertRule> rules() {
        return ruleMapper.selectList(new LambdaQueryWrapper<MonitoringAlertRule>()
                .orderByAsc(MonitoringAlertRule::getId));
    }

    /** 评估规则并返回最近告警历史（含自动触发与恢复）。 */
    public List<MonitoringAlert> alerts(Long userId) {
        SimulatedSystem state = stateProvider.getHospitalState(userId);
        List<MonitoringAlertRule> rules = rules();
        List<MonitoringAlert> firing = evaluate(state, rules);
        List<MonitoringAlert> existing = alertMapper.selectList(
                new LambdaQueryWrapper<MonitoringAlert>().eq(MonitoringAlert::getStatus, "FIRING"));

        // 恢复已不再触发的告警
        for (MonitoringAlert a : existing) {
            if (firing.stream().noneMatch(f -> same(a, f))) {
                a.setStatus("RESOLVED");
                a.setResolvedAt(LocalDateTime.now());
                alertMapper.updateById(a);
            }
        }
        // 新增触发告警
        for (MonitoringAlert f : firing) {
            if (existing.stream().noneMatch(a -> same(a, f))) {
                alertMapper.insert(f);
            }
        }
        return alertMapper.selectList(new LambdaQueryWrapper<MonitoringAlert>()
                .orderByDesc(MonitoringAlert::getId).last("LIMIT 100"));
    }

    private boolean same(MonitoringAlert a, MonitoringAlert b) {
        return a.getMetric().equals(b.getMetric())
                && java.util.Objects.equals(a.getTarget(), b.getTarget());
    }

    private List<MonitoringAlert> evaluate(SimulatedSystem state, List<MonitoringAlertRule> rules) {
        List<MonitoringAlert> result = new ArrayList<>();
        double cpu = state.cpuUsagePercent();
        double mem = state.memTotalMb() > 0 ? state.memUsedMb() * 100.0 / state.memTotalMb() : 0;
        double disk = state.diskTotalMb() > 0 ? state.diskUsedMb() * 100.0 / state.diskTotalMb() : 0;

        for (MonitoringAlertRule r : rules) {
            if (r.getEnabled() == null || r.getEnabled() != 1) {
                continue;
            }
            switch (r.getMetric()) {
                case "CPU" -> {
                    if (trigger(cpu, r)) {
                        result.add(build(r, null, cpu, "CPU 使用率 " + round1(cpu) + "% 超过阈值 " + r.getThreshold() + "%"));
                    }
                }
                case "MEMORY" -> {
                    if (trigger(mem, r)) {
                        result.add(build(r, null, mem, "内存使用率 " + round1(mem) + "% 超过阈值 " + r.getThreshold() + "%"));
                    }
                }
                case "DISK" -> {
                    if (trigger(disk, r)) {
                        result.add(build(r, null, disk, "磁盘使用率 " + round1(disk) + "% 超过阈值 " + r.getThreshold() + "%"));
                    }
                }
                case "SERVICE" -> {
                    if (r.getTarget() != null && !r.getTarget().isBlank()) {
                        boolean running = state.isServiceActive(r.getTarget());
                        boolean fire = "==".equals(r.getOperator()) && r.getThreshold() == 0 ? !running : running;
                        if (fire) {
                            result.add(build(r, r.getTarget(), running ? 1.0 : 0.0, "服务 " + r.getTarget() + " 已停止"));
                        }
                    } else {
                        for (VirtualServiceManager.ServiceState st : state.getServices().list()) {
                            if (!st.isRunning()) {
                                result.add(build(r, st.getName(), 0.0, "服务 " + st.getName() + " 已停止"));
                            }
                        }
                    }
                }
                default -> {
                }
            }
        }
        return result;
    }

    private boolean trigger(double value, MonitoringAlertRule r) {
        return switch (r.getOperator()) {
            case ">" -> value > r.getThreshold();
            case "<" -> value < r.getThreshold();
            case ">=" -> value >= r.getThreshold();
            case "<=" -> value <= r.getThreshold();
            default -> value == r.getThreshold();
        };
    }

    private MonitoringAlert build(MonitoringAlertRule r, String target, double value, String message) {
        MonitoringAlert a = new MonitoringAlert();
        a.setRuleId(r.getId());
        a.setMetric(r.getMetric());
        a.setTarget(target);
        a.setMetricValue(round1(value));
        a.setMessage(message);
        a.setSeverity(r.getSeverity());
        a.setStatus("FIRING");
        a.setCreatedAt(LocalDateTime.now());
        return a;
    }

    private static double round1(double v) {
        return Math.round(v * 10.0) / 10.0;
    }
}
