package com.medops.module.lab.dto;

/**
 * 实验环境概览（含任务数）。
 */
public record EnvironmentResponse(
        long id,
        String name,
        String code,
        String type,
        String description,
        String hostname,
        String ip,
        String os,
        Integer cpu,
        Long memoryMb,
        Long diskMb,
        long taskCount) {
}
