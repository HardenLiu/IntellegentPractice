package com.medops.module.lab.dto;

import java.time.LocalDateTime;

/** 实验快照视图。 */
public record SnapshotResponse(
        long id,
        String name,
        LocalDateTime createdAt) {
}
