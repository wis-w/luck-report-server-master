package com.luck.report.web.security.service.impl;

import com.luck.report.infra.modules.servlet.provider.ApiRequest;
import com.luck.report.web.config.properties.SystemAuthProperties;
import com.luck.report.web.config.properties.TokenProperties;
import com.luck.report.web.modules.role.domain.dto.RoleInfo;
import com.luck.report.web.modules.system.domain.entity.SysRole;
import com.luck.report.web.modules.system.domain.entity.SysUser;
import com.luck.report.web.modules.system.mapper.SysRoleMapper;
import com.luck.report.web.modules.system.mapper.SysUserMapper;
import com.luck.report.web.security.domain.bo.LoginUser;
import com.luck.report.web.security.service.TokenService;
import com.luck.report.web.security.utils.JwtUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.context.annotation.Primary;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;

/**
 * 基于数据库用户表的 Token 服务实现，替换框架默认占位实现。
 *
 * <p>登录签发由 {@code AuthService} 负责；本类负责校验与身份解析。</p>
 *
 * @author wyg
 * @since 2026-11-27
 */
@Primary
@Component("bean.dbTokenService")
public class DbTokenService implements TokenService {

    private static final Logger log = LoggerFactory.getLogger(DbTokenService.class);

    private final SysUserMapper userMapper;
    private final SysRoleMapper roleMapper;
    private final TokenProperties tokenProperties;
    private final SystemAuthProperties authProperties;

    public DbTokenService(@Qualifier("bean.sysUserMapper") SysUserMapper userMapper,
                          @Qualifier("bean.sysRoleMapper") SysRoleMapper roleMapper,
                          @Qualifier("bean.tokenProperties") TokenProperties tokenProperties,
                          @Qualifier("bean.systemAuthProperties") SystemAuthProperties authProperties) {
        this.userMapper = userMapper;
        this.roleMapper = roleMapper;
        this.tokenProperties = tokenProperties;
        this.authProperties = authProperties;
        log.info("[LuckReport-Token] 已启用数据库用户认证（DbTokenService）");
    }

    @Override
    public String generateToken(ApiRequest request) {
        return null;
    }

    @Override
    public boolean verifyToken(String token) {
        return JwtUtils.verify(token, authProperties.getJwtSecret()) != null;
    }

    @Override
    public LoginUser getCurrentUser(ApiRequest request) {
        if (request == null) {
            return null;
        }
        String token = resolveToken(request);
        if (token == null || token.isEmpty()) {
            log.debug("[LuckReport-Token] 请求未携带访问令牌: uri={}",
                    request == null ? null : request.getRequestURI());
            return null;
        }
        Map<String, Object> claims = JwtUtils.verify(token, authProperties.getJwtSecret());
        if (claims == null) {
            log.debug("[LuckReport-Token] 访问令牌无效或已过期: uri={}",
                    request == null ? null : request.getRequestURI());
            return null;
        }
        Object sub = claims.get("sub");
        if (sub == null) {
            log.warn("[LuckReport-Token] 访问令牌缺少用户标识");
            return null;
        }
        String userId = String.valueOf(sub);
        SysUser user = userMapper.selectById(userId);
        if (user == null || !Boolean.TRUE.equals(user.getEnabled())) {
            log.warn("[LuckReport-Token] 令牌用户不存在或已禁用: userId={}", userId);
            return null;
        }
        // JWT 只携带用户ID，角色实时从数据库读取，使禁用账号和权限变更立即生效。
        List<String> roles = roleMapper.selectRoleCodesByUserId(userId);
        log.debug("[LuckReport-Token] 身份解析成功: userId={}, roleCount={}", userId,
                roles == null ? 0 : roles.size());
        return new LoginUser(userId, roles == null ? Collections.<String>emptyList() : roles);
    }

    @Override
    public List<RoleInfo> listAllRoles() {
        List<SysRole> roles = roleMapper.selectList();
        List<RoleInfo> result = new ArrayList<RoleInfo>(roles.size());
        for (SysRole role : roles) {
            result.add(new RoleInfo(role.getRoleCode(), role.getRoleName()));
        }
        return result;
    }

    private String resolveToken(ApiRequest request) {
        String headerName = tokenProperties.getHeaderName();
        String token = request.getHeader(headerName);
        // 页面导航无法携带自定义请求头，因此保留 URL 令牌作为 iframe 首次 GET 的兼容入口。
        if ((token == null || token.isEmpty()) && tokenProperties.isAllowQueryToken()) {
            token = request.getParameter("token");
            if (token == null || token.isEmpty()) {
                token = request.getParameter(headerName);
            }
        }
        return token;
    }
}