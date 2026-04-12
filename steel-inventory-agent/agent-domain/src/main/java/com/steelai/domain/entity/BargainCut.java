package com.steelai.domain.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@TableName("mkt_bargain_cut")
public class BargainCut {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long bargainId;

    private String helperName;

    private String helperPhone;

    private BigDecimal cutAmount;

    private LocalDateTime cutTime;
}
