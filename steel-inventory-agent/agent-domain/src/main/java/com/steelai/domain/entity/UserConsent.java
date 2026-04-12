package com.steelai.domain.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import java.time.LocalDateTime;

@Data
@TableName("sys_user_consent")
public class UserConsent {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long tenantId;
    private Long userId;
    private String userRole;
    private String agreementCode;
    private String agreementVersion;
    private Long agreementId;
    private String contentHash;
    private String action;
    private String consentScope;
    private Integer passwordVerified;
    private LocalDateTime consentTime;
    private String ipAddress;
    private String deviceInfo;
    private String ossSnapshotUrl;
    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;
}
