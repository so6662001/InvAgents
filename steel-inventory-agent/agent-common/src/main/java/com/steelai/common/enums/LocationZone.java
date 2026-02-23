package com.steelai.common.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * 仓库区域分类 - 基于出货频率的ABC分区
 */
@Getter
@AllArgsConstructor
public enum LocationZone {

    A("A区-高频出货", 1),
    B("B区-中频出货", 2),
    C("C区-低频出货", 3);

    private final String desc;
    private final int priority;
}
