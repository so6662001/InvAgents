package com.steelai.domain.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Data
@TableName("sys_agreement")
public class Agreement {
    @TableId(type = IdType.AUTO)
    private Long id;
    private String agreementCode;
    private String agreementName;
    private String version;
    private String ossContentUrl;
    private String ossPdfUrl;
    private String ossChangelogUrl;
    private String contentHash;
    private String summaryOfChanges;
    private LocalDate effectiveDate;
    private Integer requireReconsent;
    private String consentLevel;
    private Integer mandatory;
    private String status;
    private String publisher;
    private LocalDateTime publishTime;
    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;
}
