package com.steelai.common.config;

import java.lang.annotation.*;

/**
 * 接口级权限校验注解
 * 标注在Controller方法上，AOP拦截器自动校验当前用户是否拥有该权限
 */
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
@Documented
public @interface RequirePermission {
    String value();
}
