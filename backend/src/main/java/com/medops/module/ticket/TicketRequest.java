package com.medops.module.ticket;

/** 工单创建/更新请求。 */
public record TicketRequest(
        String title,
        String category,
        String priority,
        String description,
        String status,
        String solution,
        Long assigneeId) {
}
