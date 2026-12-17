package com.medops.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.time.LocalDateTime;

/** 运维工单。 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("ticket")
public class Ticket extends BaseEntity {
    private String ticketNo;
    private String title;
    private String category;
    private String priority;
    private String status;
    private String description;
    private String solution;
    private Long creatorId;
    private Long assigneeId;
    private LocalDateTime resolvedAt;
}
