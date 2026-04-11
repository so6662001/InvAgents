package com.steelai.domain.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.steelai.domain.entity.MonthlyStats;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

@Mapper
public interface MonthlyStatsMapper extends BaseMapper<MonthlyStats> {

    /**
     * 查询某商品近N年同期窗口(目标月±1月)的月度统计
     */
    @Select("SELECT * FROM inv_monthly_stats " +
            "WHERE tenant_id = #{tenantId} AND product_id = #{productId} " +
            "AND stat_year >= #{minYear} " +
            "AND stat_month IN (#{m1}, #{m2}, #{m3}) " +
            "ORDER BY stat_year ASC, stat_month ASC")
    List<MonthlyStats> selectHistoricalWindow(
            @Param("tenantId") Long tenantId,
            @Param("productId") Long productId,
            @Param("minYear") int minYear,
            @Param("m1") int m1, @Param("m2") int m2, @Param("m3") int m3);

    /**
     * 查询某商品某年全部月度统计
     */
    @Select("SELECT * FROM inv_monthly_stats " +
            "WHERE tenant_id = #{tenantId} AND product_id = #{productId} " +
            "AND stat_year = #{year} " +
            "ORDER BY stat_month ASC")
    List<MonthlyStats> selectByYear(
            @Param("tenantId") Long tenantId,
            @Param("productId") Long productId,
            @Param("year") int year);

    /**
     * 查询某商品连续N年的全部月度统计
     */
    @Select("SELECT * FROM inv_monthly_stats " +
            "WHERE tenant_id = #{tenantId} AND product_id = #{productId} " +
            "AND stat_year >= #{minYear} " +
            "ORDER BY stat_year ASC, stat_month ASC")
    List<MonthlyStats> selectMultiYear(
            @Param("tenantId") Long tenantId,
            @Param("productId") Long productId,
            @Param("minYear") int minYear);

    /**
     * 查询某租户所有商品某年某月的统计
     */
    @Select("SELECT * FROM inv_monthly_stats " +
            "WHERE tenant_id = #{tenantId} " +
            "AND stat_year = #{year} AND stat_month = #{month}")
    List<MonthlyStats> selectAllProductsByMonth(
            @Param("tenantId") Long tenantId,
            @Param("year") int year, @Param("month") int month);
}
