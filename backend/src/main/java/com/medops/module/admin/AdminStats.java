package com.medops.module.admin;

import java.util.Map;

/** 平台统计。 */
public record AdminStats(
        long userCount,
        long studentCount,
        long adminCount,
        long knowledgeCount,
        long labTaskCount,
        long examCount,
        long ticketCount,
        long activeAlertCount,
        Map<String, Long> examsByType) {
}
