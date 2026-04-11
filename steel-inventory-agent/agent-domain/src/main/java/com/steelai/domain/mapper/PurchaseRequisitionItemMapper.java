package com.steelai.domain.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.steelai.domain.entity.PurchaseRequisitionItem;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import java.util.List;

@Mapper
public interface PurchaseRequisitionItemMapper extends BaseMapper<PurchaseRequisitionItem> {

    @Select("SELECT * FROM inv_purchase_requisition_item WHERE req_id = #{reqId} ORDER BY id")
    List<PurchaseRequisitionItem> selectByReqId(@Param("reqId") Long reqId);
}
