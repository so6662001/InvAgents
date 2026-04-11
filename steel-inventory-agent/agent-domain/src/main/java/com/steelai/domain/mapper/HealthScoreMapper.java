package com.steelai.domain.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.steelai.domain.entity.HealthScore;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface HealthScoreMapper extends BaseMapper<HealthScore> {
}
