package com.medops.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;

@Data
@EqualsAndHashCode(callSuper = true)
@TableName("lab_environment")
public class LabEnvironment extends BaseEntity {
    private String name;
    private String code;
    private String type;
    private String description;
    private String initialState;
    private String hostname;
    private String ip;
    private String os;
    private Integer cpu;
    private Long memoryMb;
    private Long diskMb;
}
