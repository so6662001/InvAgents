package com.steelai.domain.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.steelai.domain.entity.MarketPrice;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

@Mapper
public interface MarketPriceMapper extends BaseMapper<MarketPrice> {

    @Select("SELECT category, " +
            "AVG(price) as avg_price, " +
            "SUM(price_change) as total_change " +
            "FROM inv_market_price " +
            "WHERE (tenant_id = #{tenantId} OR tenant_id = 0) " +
            "AND price_date BETWEEN #{startDate} AND #{endDate} " +
            "GROUP BY category")
    List<Map<String, Object>> selectAvgPriceByCategory(
            @Param("tenantId") Long tenantId,
            @Param("startDate") LocalDate startDate,
            @Param("endDate") LocalDate endDate);
}
