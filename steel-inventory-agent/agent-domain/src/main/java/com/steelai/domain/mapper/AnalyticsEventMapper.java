package com.steelai.domain.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.steelai.domain.entity.AnalyticsEvent;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface AnalyticsEventMapper extends BaseMapper<AnalyticsEvent> {
}
