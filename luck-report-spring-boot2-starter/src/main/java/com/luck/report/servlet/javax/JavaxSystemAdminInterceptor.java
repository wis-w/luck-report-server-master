package com.luck.report.servlet.javax;

import com.luck.report.infra.modules.servlet.provider.ApiRequest;
import com.luck.report.infra.modules.servlet.utils.HttpUtils;
import com.luck.report.web.config.properties.TokenProperties;
import com.luck.report.web.handler.SystemAdminInterceptorHandler;
import com.luck.report.web.security.service.MenuPermissionService;
import org.springframework.web.servlet.HandlerInterceptor;

import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

/**
 * javax Servlet 系统管理员权限拦截器。
 *
 * @author wyg
 * @since 2026-11-27
 */
public class JavaxSystemAdminInterceptor extends SystemAdminInterceptorHandler implements HandlerInterceptor {

    public JavaxSystemAdminInterceptor(MenuPermissionService menuPermissionService,
                                       TokenProperties tokenProperties) {
        super(menuPermissionService, tokenProperties);
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) throws Exception {
        ApiRequest apiReq = HttpUtils.wrapRequest(request);
        return super.preHandle(apiReq, handler);
    }
}