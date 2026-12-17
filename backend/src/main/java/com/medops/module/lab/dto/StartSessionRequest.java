package com.medops.module.lab.dto;

/**
 * 启动实验会话请求。
 */
public record StartSessionRequest(Long environmentId, Long taskId) {
}
