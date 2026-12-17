package com.medops.module.log;

import com.medops.common.result.PageResult;
import com.medops.module.lab.sim.SimulatedSystem;
import com.medops.module.lab.sim.VirtualLogManager;
import com.medops.module.monitoring.HospitalStateProvider;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * 日志中心服务：查询虚拟医院系统日志（模拟数据）。
 */
@Service
@RequiredArgsConstructor
public class LogService {

    private final HospitalStateProvider stateProvider;

    public PageResult<LogEntryResponse> query(Long userId, String unit, String keyword, String level,
                                              int page, int size) {
        SimulatedSystem state = stateProvider.getHospitalState(userId);
        List<VirtualLogManager.LogEntry> entries = state.getLogs().getEntries();
        List<LogEntryResponse> result = new ArrayList<>();
        for (VirtualLogManager.LogEntry e : entries) {
            String lv = levelOf(e.getMessage());
            if (unit != null && !unit.isBlank() && !unit.equals(e.getUnit())) {
                continue;
            }
            if (keyword != null && !keyword.isBlank()
                    && !e.getMessage().toLowerCase().contains(keyword.toLowerCase())) {
                continue;
            }
            if (level != null && !level.isBlank() && !lv.equalsIgnoreCase(level)) {
                continue;
            }
            result.add(new LogEntryResponse(e.getTime(), e.getUnit(), lv, e.getMessage()));
        }
        result.sort(Comparator.comparing(LogEntryResponse::time).reversed());
        int total = result.size();
        int from = (page - 1) * size;
        int to = Math.min(from + size, total);
        List<LogEntryResponse> pageData = from >= total ? List.of() : result.subList(from, to);
        return PageResult.of(pageData, total, page, size);
    }

    public List<String> sources(Long userId) {
        SimulatedSystem state = stateProvider.getHospitalState(userId);
        return state.getLogs().getEntries().stream()
                .map(VirtualLogManager.LogEntry::getUnit).distinct().sorted().toList();
    }

    private static String levelOf(String message) {
        if (message == null) {
            return "INFO";
        }
        String m = message.toUpperCase();
        if (m.contains("ERROR") || m.contains("FAIL") || m.contains("CRITICAL")) {
            return "ERROR";
        }
        if (m.contains("WARN")) {
            return "WARN";
        }
        return "INFO";
    }
}
