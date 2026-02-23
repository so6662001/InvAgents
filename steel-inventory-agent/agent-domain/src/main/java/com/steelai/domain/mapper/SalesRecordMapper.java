package com.steelai.domain.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.steelai.domain.entity.SalesRecord;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

@Mapper
public interface SalesRecordMapper extends BaseMapper<SalesRecord> {

    @Select("SELECT product_id, " +
            "AVG(quantity) as avg_daily_qty, " +
            "STDDEV(quantity) as std_daily_qty, " +
            "COUNT(DISTINCT order_date) as active_days, " +
            "COUNT(*) as total_orders, " +
            "AVG(pickup_qty) as avg_pickup_qty " +
            "FROM inv_sales_record " +
            "WHERE tenant_id = #{tenantId} AND order_date BETWEEN #{startDate} AND #{endDate} " +
            "GROUP BY product_id")
    List<Map<String, Object>> selectSalesStats(@Param("tenantId") Long tenantId,
                                                @Param("startDate") LocalDate startDate,
                                                @Param("endDate") LocalDate endDate);

    @Select("SELECT order_date, COUNT(*) as order_count, SUM(quantity) as total_qty " +
            "FROM inv_sales_record " +
            "WHERE tenant_id = #{tenantId} AND product_id = #{productId} " +
            "AND order_date BETWEEN #{startDate} AND #{endDate} " +
            "GROUP BY order_date ORDER BY order_date")
    List<Map<String, Object>> selectDailySales(@Param("tenantId") Long tenantId,
                                                @Param("productId") Long productId,
                                                @Param("startDate") LocalDate startDate,
                                                @Param("endDate") LocalDate endDate);
}
