package com.medops.module.log;

import java.time.LocalDateTime;

/** 日志条目。 */
public record LogEntryResponse(LocalDateTime time, String unit, String level, String message) {
}
