package com.steelai.domain.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.steelai.domain.entity.PurchaseRecord;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

@Mapper
public interface PurchaseRecordMapper extends BaseMapper<PurchaseRecord> {

    @Select("SELECT product_id, " +
            "AVG(DATEDIFF(actual_arrival_date, order_date)) as avg_lead_time, " +
            "STDDEV(DATEDIFF(actual_arrival_date, order_date)) as std_lead_time " +
            "FROM inv_purchase_record " +
            "WHERE tenant_id = #{tenantId} AND actual_arrival_date IS NOT NULL " +
            "AND order_date BETWEEN #{startDate} AND #{endDate} " +
            "GROUP BY product_id")
    List<Map<String, Object>> selectLeadTimeStats(@Param("tenantId") Long tenantId,
                                                   @Param("startDate") LocalDate startDate,
                                                   @Param("endDate") LocalDate endDate);
}
