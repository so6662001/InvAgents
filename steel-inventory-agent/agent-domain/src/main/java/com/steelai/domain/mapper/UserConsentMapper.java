package com.steelai.domain.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.steelai.domain.entity.UserConsent;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface UserConsentMapper extends BaseMapper<UserConsent> {
}
