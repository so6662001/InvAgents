package com.steelai.domain.dto;

import com.steelai.common.model.PageQuery;
import lombok.Data;
import lombok.EqualsAndHashCode;

@Data
@EqualsAndHashCode(callSuper = true)
public class InventoryQueryDTO extends PageQuery {

    private String category;
    private String spec;
    private String material;
    private String warehouseCode;
    /** 库存状态筛选：NORMAL/BACKLOG/SLOW_MOVING/SHORTAGE */
    private String status;
    /** 库龄范围 */
    private Integer minStockAge;
    private Integer maxStockAge;
}
