package com.steelai.domain.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.steelai.domain.entity.RegionalPrice;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import java.time.LocalDate;
import java.util.List;

@Mapper
public interface RegionalPriceMapper extends BaseMapper<RegionalPrice> {

    @Select("SELECT * FROM inv_regional_price " +
            "WHERE tenant_id = #{tenantId} AND price_date = #{date} " +
            "ORDER BY category, spec")
    List<RegionalPrice> selectByDate(@Param("tenantId") Long tenantId,
                                      @Param("date") LocalDate date);

    @Select("SELECT * FROM inv_regional_price " +
            "WHERE tenant_id = #{tenantId} AND category = #{category} " +
            "AND price_date BETWEEN #{start} AND #{end} " +
            "ORDER BY price_date ASC")
    List<RegionalPrice> selectCategoryHistory(@Param("tenantId") Long tenantId,
                                               @Param("category") String category,
                                               @Param("start") LocalDate start,
                                               @Param("end") LocalDate end);
}
