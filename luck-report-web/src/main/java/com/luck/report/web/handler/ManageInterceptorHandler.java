package com.luck.report.web.handler;

import com.luck.report.infra.modules.servlet.provider.ApiRequest;
import com.luck.report.web.config.properties.TokenProperties;
import com.luck.report.web.exception.AuthException;
import com.luck.report.web.security.service.MenuPermissionService;
import lombok.extern.slf4j.Slf4j;

/**
 * 管理端菜单权限拦截：按请求 URI 归属的菜单校验当前用户角色授权。
 */
@Slf4j
public class ManageInterceptorHandler {
    private final MenuPermissionService menuPermissionService;
    private final TokenProperties tokenProperties;

    public ManageInterceptorHandler(MenuPermissionService menuPermissionService,
                                    TokenProperties tokenProperties) {
        this.menuPermissionService = menuPermissionService;
        this.tokenProperties = tokenProperties;
    }

    public boolean preHandle(ApiRequest apiReq) {
        if (tokenProperties == null || !tokenProperties.isEnabled()) {
            return true;
        }

        if (!menuPermissionService.canAccessManage(apiReq)) {
            log.warn("管理端菜单权限拒绝: uri={}", apiReq.getRequestURI());
            throw new AuthException("error.auth.noMenuPermission");
        }

        return true;
    }
}