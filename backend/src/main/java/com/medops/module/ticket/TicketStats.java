package com.medops.module.ticket;

import java.util.Map;

/** 工单统计。 */
public record TicketStats(long total, long pending, long processing, long resolved, Map<String, Long> byCategory) {
}
