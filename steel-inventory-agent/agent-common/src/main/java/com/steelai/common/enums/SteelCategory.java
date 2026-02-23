package com.steelai.common.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * 钢材品类枚举 - 影响安全库存算法参数
 */
@Getter
@AllArgsConstructor
public enum SteelCategory {

    REBAR("螺纹钢", 1.0, 7),
    WIRE_ROD("线材", 1.0, 7),
    HOT_ROLLED_COIL("热轧卷板", 1.2, 10),
    COLD_ROLLED_COIL("冷轧卷板", 1.3, 12),
    MEDIUM_PLATE("中厚板", 1.1, 10),
    SECTION_STEEL("型钢", 0.9, 8),
    PIPE("管材", 1.1, 10),
    STAINLESS("不锈钢", 1.5, 14),
    OTHER("其他", 1.0, 7);

    private final String desc;
    /** 品类波动系数，越大表示需求波动越大 */
    private final double volatilityFactor;
    /** 采购提前期（天） */
    private final int leadTimeDays;
}
