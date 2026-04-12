package com.steelai.domain.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("mkt_feature_unlock")
public class FeatureUnlock {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long tenantId;

    private Long userId;

    private String featureCode;

    private String featureName;

    private String taskDesc;

    private Integer taskTarget;

    private Integer taskProgress;

    private Integer unlocked;

    private LocalDateTime unlockTime;

    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;
}
