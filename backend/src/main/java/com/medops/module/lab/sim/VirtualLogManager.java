package com.medops.module.lab.sim;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

/** 虚拟系统日志管理器（journalctl 数据源）。 */
public class VirtualLogManager {

    private static final DateTimeFormatter FMT = DateTimeFormatter.ofPattern("MMM dd HH:mm:ss");
    private List<LogEntry> entries = new ArrayList<>();

    public VirtualLogManager() {
    }

    public static class LogEntry {
        private LocalDateTime time;
        private String unit;
        private String message;

        public LogEntry() {
        }

        public LogEntry(LocalDateTime time, String unit, String message) {
            this.time = time;
            this.unit = unit;
            this.message = message;
        }

        public String format() {
            return time.format(FMT) + " " + unit + " " + message;
        }

        public LocalDateTime getTime() { return time; }
        public void setTime(LocalDateTime time) { this.time = time; }
        public String getUnit() { return unit; }
        public void setUnit(String unit) { this.unit = unit; }
        public String getMessage() { return message; }
        public void setMessage(String message) { this.message = message; }
    }

    public void append(String unit, String message) {
        entries.add(new LogEntry(LocalDateTime.now(), unit, message));
    }

    public List<LogEntry> query(String unit) {
        if (unit == null || unit.isBlank()) {
            return new ArrayList<>(entries);
        }
        return entries.stream().filter(e -> unit.equals(e.getUnit())).collect(Collectors.toList());
    }

    public List<LogEntry> getEntries() { return entries; }
    public void setEntries(List<LogEntry> entries) { this.entries = entries; }
}
