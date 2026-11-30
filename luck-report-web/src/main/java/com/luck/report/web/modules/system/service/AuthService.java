package com.luck.report.web.modules.system.service;

import com.luck.report.core.exception.ReportBizException;
import com.luck.report.infra.modules.servlet.provider.ApiRequest;
import com.luck.report.infra.modules.servlet.utils.HttpUtils;
import com.luck.report.web.config.properties.SystemAuthProperties;
import com.luck.report.web.config.properties.TokenProperties;
import com.luck.report.web.exception.TokenException;
import com.luck.report.web.modules.system.domain.dto.LoginDTO;
import com.luck.report.web.modules.system.domain.dto.UserPasswordDTO;
import com.luck.report.web.modules.system.domain.dto.UserProfileDTO;
import com.luck.report.web.modules.system.domain.entity.SysUser;
import com.luck.report.web.modules.system.domain.vo.CurrentUserVO;
import com.luck.report.web.modules.system.domain.vo.LoginVO;
import com.luck.report.web.modules.system.mapper.SysMenuMapper;
import com.luck.report.web.modules.system.mapper.SysRoleMapper;
import com.luck.report.web.modules.system.mapper.SysUserMapper;
import com.luck.report.web.security.domain.bo.LoginUser;
import com.luck.report.web.security.service.MenuPermissionService;
import com.luck.report.web.security.service.TokenService;
import com.luck.report.web.security.utils.JwtUtils;
import com.luck.report.web.security.utils.PasswordUtils;
import org.apache.commons.lang3.StringUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * 登录认证服务。
 *
 * @author wyg
 * @since 2026-11-27
 */
@Service("bean.systemAuthService")
public class AuthService {

    private static final Logger log = LoggerFactory.getLogger(AuthService.class);

    /**
     * 鉴权关闭时用于占位的管理员角色编码。
     */
    private static final String PSEUDO_ADMIN_ROLE = "ADMIN";

    private final SysUserMapper userMapper;
    private final SysRoleMapper roleMapper;
    private final SysMenuMapper menuMapper;
    private final TokenService tokenService;
    private final TokenProperties tokenProperties;
    private final SystemAuthProperties authProperties;
    private final MenuPermissionService menuPermissionService;

    public AuthService(@Qualifier("bean.sysUserMapper") SysUserMapper userMapper,
                       @Qualifier("bean.sysRoleMapper") SysRoleMapper roleMapper,
                       @Qualifier("bean.sysMenuMapper") SysMenuMapper menuMapper,
                       TokenService tokenService,
                       @Qualifier("bean.tokenProperties") TokenProperties tokenProperties,
                       @Qualifier("bean.systemAuthProperties") SystemAuthProperties authProperties,
                       @Qualifier("bean.menuPermissionService") MenuPermissionService menuPermissionService) {
        this.userMapper = userMapper;
        this.roleMapper = roleMapper;
        this.menuMapper = menuMapper;
        this.tokenService = tokenService;
        this.tokenProperties = tokenProperties;
        this.authProperties = authProperties;
        this.menuPermissionService = menuPermissionService;
    }

    public LoginVO login(LoginDTO dto) {
        if (dto == null || StringUtils.isBlank(dto.getUsername())
                || StringUtils.isBlank(dto.getPassword())) {
            throw new ReportBizException("error.auth.loginFailed");
        }
        String username = dto.getUsername().trim();
        SysUser user = userMapper.selectByUsername(username);
        if (user == null) {
            log.warn("[LuckReport-Auth] 登录失败，用户不存在: username={}", username);
            throw new ReportBizException("error.auth.loginFailed");
        }
        if (!PasswordUtils.matches(dto.getPassword(), user.getPassword())) {
            log.warn("[LuckReport-Auth] 登录失败，密码错误: userId={}, username={}", user.getId(), username);
            throw new ReportBizException("error.auth.loginFailed");
        }
        if (!Boolean.TRUE.equals(user.getEnabled())) {
            log.warn("[LuckReport-Auth] 登录失败，用户已禁用: userId={}, username={}", user.getId(), username);
            throw new ReportBizException("error.auth.userDisabled");
        }
        long ttlMillis = Math.max(1, authProperties.getTokenExpireHours()) * 3600L * 1000L;
        String token = JwtUtils.createToken(user.getId(), user.getUsername(),
                authProperties.getJwtSecret(), ttlMillis);

        LoginVO vo = new LoginVO();
        vo.setToken(token);
        vo.setExpiresIn(ttlMillis / 1000);
        vo.setUser(buildUserVO(user));
        log.info("[LuckReport-Auth] 登录成功: userId={}, username={}", user.getId(), user.getUsername());
        return vo;
    }

    public CurrentUserVO currentUser() {
        if (!tokenProperties.isEnabled()) {
            return buildPseudoAdminVO();
        }
        return buildUserVO(requireCurrentUser());
    }

    public CurrentUserVO updateProfile(UserProfileDTO dto) {
        if (dto == null || StringUtils.isBlank(dto.getNickname())) {
            throw new ReportBizException("error.auth.nicknameRequired");
        }
        String nickname = dto.getNickname().trim();
        if (nickname.length() > 128) {
            throw new ReportBizException("error.auth.nicknameTooLong");
        }
        SysUser user = requireCurrentUser();
        user.setNickname(nickname);
        user.setUpdateBy(user.getId());
        user.setUpdateTime(LocalDateTime.now());
        userMapper.update(user);
        log.info("[LuckReport-Auth] 更新个人资料成功: userId={}", user.getId());
        return buildUserVO(user);
    }

    public void changePassword(UserPasswordDTO dto) {
        if (dto == null || StringUtils.isBlank(dto.getOldPassword())) {
            throw new ReportBizException("error.auth.oldPasswordInvalid");
        }
        if (StringUtils.isBlank(dto.getNewPassword()) || dto.getNewPassword().length() < 6) {
            throw new ReportBizException("error.auth.passwordTooShort");
        }
        SysUser user = requireCurrentUser();
        if (!PasswordUtils.matches(dto.getOldPassword(), user.getPassword())) {
            throw new ReportBizException("error.auth.oldPasswordInvalid");
        }
        if (dto.getOldPassword().equals(dto.getNewPassword())) {
            throw new ReportBizException("error.auth.passwordUnchanged");
        }
        userMapper.updatePassword(user.getId(), PasswordUtils.hash(dto.getNewPassword()),
                user.getId(), LocalDateTime.now());
        log.info("[LuckReport-Auth] 修改密码成功: userId={}", user.getId());
    }

    private SysUser requireCurrentUser() {
        if (!tokenProperties.isEnabled()) {
            throw new TokenException("error.token.invalid");
        }
        ApiRequest request = HttpUtils.getRequest();
        LoginUser loginUser = tokenService.getCurrentUser(request);
        if (loginUser == null || StringUtils.isBlank(loginUser.getId())) {
            throw new TokenException("error.token.invalid");
        }
        SysUser user = userMapper.selectById(loginUser.getId());
        if (user == null || !Boolean.TRUE.equals(user.getEnabled())) {
            throw new TokenException("error.token.invalid");
        }
        return user;
    }

    public void logout() {
        // 无状态令牌，客户端清除本地 token 即可
        log.info("[LuckReport-Auth] 用户请求退出登录");
    }

    private CurrentUserVO buildUserVO(SysUser user) {
        List<String> roles = roleMapper.selectRoleCodesByUserId(user.getId());
        if (roles == null) {
            roles = Collections.emptyList();
        }
        LoginUser loginUser = new LoginUser(user.getId(), roles);
        // 当前用户信息与拦截器复用同一权限计算逻辑，保证菜单显示和服务端校验一致。
        CurrentUserVO vo = new CurrentUserVO();
        vo.setUserId(user.getId());
        vo.setUsername(user.getUsername());
        vo.setNickname(user.getNickname());
        vo.setRoles(new ArrayList<String>(roles));
        vo.setIsAdmin(menuPermissionService.isAdmin(loginUser));
        vo.setMenus(new ArrayList<String>(menuPermissionService.getMenuKeys(loginUser)));
        vo.setMenuItems(menuPermissionService.getMenuItems(loginUser));
        vo.setMenuPaths(menuPermissionService.getAllMenuPaths());
        log.debug("[LuckReport-Auth] 当前用户权限解析完成: userId={}, roles={}, menus={}",
                user.getId(), roles, vo.getMenus().size());
        return vo;
    }

    /**
     * 关闭 token 校验时返回全权限虚拟用户，保持前端引导脚本行为一致。
     */
    private CurrentUserVO buildPseudoAdminVO() {
        // 关闭鉴权时构造虚拟管理员，避免前端因 /me 失败而无法加载控制台。
        CurrentUserVO vo = new CurrentUserVO();
        vo.setUserId("1");
        vo.setUsername("admin");
        vo.setNickname("系统内置管理员（鉴权未启用）");
        vo.setIsAdmin(true);
        vo.setRoles(Collections.singletonList(PSEUDO_ADMIN_ROLE));
        vo.setMenus(menuMapper.selectAllMenuKeys());
        vo.setMenuItems(menuMapper.selectAll());
        vo.setMenuPaths(menuPermissionService.getAllMenuPaths());
        return vo;
    }
}