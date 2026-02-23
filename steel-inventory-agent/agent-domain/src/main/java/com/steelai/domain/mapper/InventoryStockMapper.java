package com.steelai.domain.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.steelai.domain.entity.InventoryStock;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

@Mapper
public interface InventoryStockMapper extends BaseMapper<InventoryStock> {

    @Select("SELECT product_id, SUM(quantity) as total_qty FROM inv_stock " +
            "WHERE tenant_id = #{tenantId} GROUP BY product_id")
    List<Map<String, Object>> selectProductStockSummary(@Param("tenantId") Long tenantId);

    @Select("SELECT product_id, SUM(quantity) as total_qty FROM inv_stock " +
            "WHERE tenant_id = #{tenantId} AND stock_age >= #{minAge} GROUP BY product_id")
    List<Map<String, Object>> selectBacklogStock(@Param("tenantId") Long tenantId,
                                                  @Param("minAge") int minAge);
}
