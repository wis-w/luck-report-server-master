package com.luck.report.web.handler;

import com.luck.report.infra.modules.servlet.provider.ApiRequest;
import com.luck.report.web.annotation.Anonymous;
import com.luck.report.web.config.properties.TokenProperties;
import com.luck.report.web.exception.AuthException;
import com.luck.report.web.security.service.MenuPermissionService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.method.HandlerMethod;

/**
 * 系统管理接口拦截：仅系统管理员可访问。
 *
 * @author wyg
 * @since 2026-11-27
 */
@Slf4j
public class SystemAdminInterceptorHandler {

    private final MenuPermissionService menuPermissionService;
    private final TokenProperties tokenProperties;

    public SystemAdminInterceptorHandler(MenuPermissionService menuPermissionService,
                                         TokenProperties tokenProperties) {
        this.menuPermissionService = menuPermissionService;
        this.tokenProperties = tokenProperties;
    }

    public boolean preHandle(ApiRequest apiReq, Object handler) {
        if (tokenProperties == null || !tokenProperties.isEnabled()) {
            log.debug("[LuckReport-Admin] 登录认证未启用，跳过系统管理员校验: uri={}",
                    apiReq == null ? null : apiReq.getRequestURI());
            return true;
        }
        // 登录等匿名接口不经过系统管理员校验。
        if (isAnnotatedAnonymous(handler)) {
            log.debug("[LuckReport-Admin] 匿名接口跳过系统管理员校验: uri={}",
                    apiReq == null ? null : apiReq.getRequestURI());
            return true;
        }
        if (!menuPermissionService.isAdmin(apiReq)) {
            log.warn("[LuckReport-Admin] 系统管理权限拒绝: uri={}", apiReq.getRequestURI());
            throw new AuthException("error.auth.notSystemAdmin");
        }
        log.debug("[LuckReport-Admin] 系统管理员校验通过: uri={}", apiReq.getRequestURI());
        return true;
    }

    private boolean isAnnotatedAnonymous(Object handler) {
        if (!(handler instanceof HandlerMethod)) {
            return false;
        }
        HandlerMethod hm = (HandlerMethod) handler;
        return hm.getMethodAnnotation(Anonymous.class) != null
                || hm.getBeanType().getAnnotation(Anonymous.class) != null;
    }
}