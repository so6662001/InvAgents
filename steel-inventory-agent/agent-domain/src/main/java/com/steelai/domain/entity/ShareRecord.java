package com.steelai.domain.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("mkt_share_record")
public class ShareRecord {

    @TableId(type = IdType.AUTO)
    private Long id;

    private String shareCode;

    private Long sharerUserId;

    private Long sharerTenantId;

    private String templateCode;

    private String shareType;

    private String shareUrl;

    private Long inviteeUserId;

    private Long inviteeTenantId;

    private String inviteeStatus;

    private Integer sharerPoints;

    private Integer inviteePoints;

    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;
}
