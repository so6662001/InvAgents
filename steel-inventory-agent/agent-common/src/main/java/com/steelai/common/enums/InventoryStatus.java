package com.steelai.common.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

@Getter
@AllArgsConstructor
public enum InventoryStatus {

    NORMAL(0, "正常"),
    BACKLOG(1, "积压"),
    SLOW_MOVING(2, "滞销"),
    SHORTAGE(3, "缺货");

    private final int code;
    private final String desc;
}
