package com.steelai.domain.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import java.time.LocalDateTime;

@Data
@TableName("sys_audit_log")
public class AuditLog {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long tenantId;
    private Long userId;
    private String username;
    private String action;
    private String targetType;
    private String targetId;
    private String beforeValue;
    private String afterValue;
    private String ipAddress;
    private String deviceInfo;
    private String riskLevel;
    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;
}
