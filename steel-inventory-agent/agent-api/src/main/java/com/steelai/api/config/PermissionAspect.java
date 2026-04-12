package com.steelai.api.config;

import com.steelai.common.config.RequirePermission;
import com.steelai.common.exception.BizException;
import com.steelai.service.auth.AuthService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.aspectj.lang.reflect.MethodSignature;
import org.springframework.stereotype.Component;

@Slf4j
@Aspect
@Component
@RequiredArgsConstructor
public class PermissionAspect {

    private final AuthService authService;

    @Around("@annotation(com.steelai.common.config.RequirePermission)")
    public Object checkPermission(ProceedingJoinPoint pjp) throws Throwable {
        MethodSignature sig = (MethodSignature) pjp.getSignature();
        RequirePermission ann = sig.getMethod().getAnnotation(RequirePermission.class);
        String perm = ann.value();

        if (!authService.hasPermission(perm)) {
            log.warn("权限不足: 用户尝试访问 {} 需要权限 {}", sig.getMethod().getName(), perm);
            throw new BizException(403, "权限不足，需要权限: " + perm);
        }

        return pjp.proceed();
    }
}
