package com.luck.report.web.security.service;

import com.luck.report.infra.modules.servlet.provider.ApiRequest;
import com.luck.report.web.config.properties.TokenProperties;
import com.luck.report.web.modules.system.domain.entity.RoleMenuRel;
import com.luck.report.web.modules.system.domain.entity.SysMenu;
import com.luck.report.web.modules.system.domain.entity.SysRole;
import com.luck.report.web.modules.system.mapper.SysMenuMapper;
import com.luck.report.web.modules.system.mapper.SysRoleMapper;
import com.luck.report.web.security.domain.bo.LoginUser;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 角色-菜单权限判定服务。
 *
 * <p>菜单编码与后端功能模块一一对应，管理端请求按 URI 归属到菜单后校验。</p>
 *
 * @author wyg
 * @since 2026-11-27
 */
@Service("bean.menuPermissionService")
public class MenuPermissionService {

    private static final Logger log = LoggerFactory.getLogger(MenuPermissionService.class);

    public static final String MENU_REPORT_MANAGE = "report_manage";

    public static final String MENU_DATASOURCE = "datasource";

    public static final String MENU_DATASET = "dataset";

    public static final String MENU_MODEL_CONFIG = "model_config";

    public static final String MENU_AGENT_RULE = "agent_rule";

    public static final String MENU_BUSINESS_KNOWLEDGE = "business_knowledge";

    public static final String MENU_AGENT_KNOWLEDGE = "agent_knowledge";

    public static final String MENU_ROLE = "role";

    public static final String MENU_DESIGNER = "designer";

    public static final String MENU_SYSTEM_CONSOLE = "system_console";

    public static final String MENU_GROUP_REPORT = "report_group";

    public static final String MENU_GROUP_DATA = "data_group";

    public static final String MENU_GROUP_AI = "ai_group";

    public static final String MENU_SYSTEM_USER = "system_user";

    public static final String MENU_SYSTEM_ROLE = "system_role";

    public static final String MENU_SYSTEM_MENU = "system_menu";

    /**
     * 内置菜单与后端功能模块一一对应，禁止从数据库删除，避免权限映射失效。
     */
    private static final Set<String> BUILT_IN_MENU_KEYS = new HashSet<String>();

    static {
        Collections.addAll(BUILT_IN_MENU_KEYS,
                MENU_REPORT_MANAGE,
                MENU_DATASOURCE,
                MENU_DATASET,
                MENU_MODEL_CONFIG,
                MENU_AGENT_RULE,
                MENU_BUSINESS_KNOWLEDGE,
                MENU_AGENT_KNOWLEDGE,
                MENU_ROLE,
                MENU_DESIGNER,
                MENU_SYSTEM_CONSOLE,
                MENU_GROUP_REPORT,
                MENU_GROUP_DATA,
                MENU_GROUP_AI,
                MENU_SYSTEM_USER,
                MENU_SYSTEM_ROLE,
                MENU_SYSTEM_MENU);
    }

    /**
     * URI 片段 → 菜单编码，按顺序匹配（长片段在前避免误命中）。
     */
    private static final String[][] URI_MENU_RULES = {
            {"/agent/trace", MENU_AGENT_RULE},
            {"/agent_knowledge", MENU_AGENT_KNOWLEDGE},
            {"/agent_rule", MENU_AGENT_RULE},
            {"/business_knowledge", MENU_BUSINESS_KNOWLEDGE},
            {"/model_config", MENU_MODEL_CONFIG},
            {"/report_dataset", MENU_DATASET},
            {"/report_datasource", MENU_DATASOURCE},
            {"/datasource", MENU_DATASOURCE},
            {"/designer", MENU_DESIGNER},
            {"/system_console", MENU_SYSTEM_CONSOLE},
            {"/import", MENU_REPORT_MANAGE},
            {"/manage", MENU_REPORT_MANAGE},
            {"/role", MENU_ROLE},
            {"/vector", MENU_AGENT_KNOWLEDGE},
            {"/chat", MENU_DESIGNER},
            {"/sessions", MENU_DESIGNER}
    };

    private final TokenService tokenService;
    private final TokenProperties tokenProperties;
    private final SysRoleMapper roleMapper;
    private final SysMenuMapper menuMapper;

    public MenuPermissionService(TokenService tokenService,
                                 @Qualifier("bean.tokenProperties") TokenProperties tokenProperties,
                                 @Qualifier("bean.sysRoleMapper") SysRoleMapper roleMapper,
                                 @Qualifier("bean.sysMenuMapper") SysMenuMapper menuMapper) {
        this.tokenService = tokenService;
        this.tokenProperties = tokenProperties;
        this.roleMapper = roleMapper;
        this.menuMapper = menuMapper;
    }

    public boolean isAuthEnabled() {
        return tokenProperties != null && tokenProperties.isEnabled();
    }

    /**
     * 是否系统管理员：配置的角色白名单命中，或用户拥有 is_admin 角色。
     */
    public boolean isAdmin(LoginUser user) {
        if (!isAuthEnabled()) {
            return true;
        }
        if (user == null || user.getRoles() == null || user.getRoles().isEmpty()) {
            return false;
        }
        // 配置白名单用于兼容报表预览角色，数据库 is_admin 用于识别自建系统管理员。
        List<String> adminRoles = tokenProperties.getAdminRoles();
        if (adminRoles != null && !adminRoles.isEmpty()
                && user.getRoles().stream().anyMatch(adminRoles::contains)) {
            return true;
        }
        for (SysRole role : roleMapper.selectList()) {
            if (Boolean.TRUE.equals(role.getAdmin())
                    && user.getRoles().contains(role.getRoleCode())) {
                return true;
            }
        }
        return false;
    }

    public boolean isAdmin(ApiRequest request) {
        if (!isAuthEnabled()) {
            return true;
        }
        return isAdmin(tokenService.getCurrentUser(request));
    }

    /**
     * 当前请求是否拥有指定菜单权限。
     */
    public boolean hasMenuKey(ApiRequest request, String menuKey) {
        if (!isAuthEnabled()) {
            return true;
        }
        LoginUser user = tokenService.getCurrentUser(request);
        boolean allowed = user != null && getMenuKeys(user).contains(menuKey);
        if (!allowed) {
            log.debug("[LuckReport-Permission] 菜单权限校验未通过: uri={}, menuKey={}, userId={}",
                    request == null ? null : request.getRequestURI(), menuKey,
                    user == null ? null : user.getId());
        }
        return allowed;
    }

    /**
     * 用户可访问的菜单编码集合（管理员返回全部）。
     */
    public Set<String> getMenuKeys(LoginUser user) {
        return getMenuKeys(menuMapper.selectAll(), user);
    }

    /**
     * 当前用户有权限的菜单元数据（含隐藏菜单，供路由守卫使用；前端按 visible 渲染）。
     */
    public List<SysMenu> getMenuItems(LoginUser user) {
        List<SysMenu> menus = menuMapper.selectAll();
        if (!isAuthEnabled()) {
            return menus;
        }
        if (user == null) {
            return Collections.emptyList();
        }
        boolean admin = isAdmin(user);
        Set<String> keys = getMenuKeys(menus, user);
        List<SysMenu> result = new ArrayList<SysMenu>(menus.size());
        for (SysMenu menu : menus) {
            // 分组节点不承载接口权限，只要用户能看到任一子菜单就需要显示对应分组。
            if (menu.getPath() == null || menu.getPath().trim().isEmpty()) {
                if (admin || !Boolean.TRUE.equals(menu.getAdminOnly())) {
                    result.add(menu);
                }
                continue;
            }
            if (!keys.contains(menu.getMenuKey())) {
                continue;
            }
            // 管理员专属菜单即使被误授权给普通角色，也不会出现在普通用户侧栏。
            if (!admin && Boolean.TRUE.equals(menu.getAdminOnly())) {
                continue;
            }
            result.add(menu);
        }
        return result;
    }

    public boolean isBuiltInMenuKey(String menuKey) {
        return BUILT_IN_MENU_KEYS.contains(menuKey);
    }

    /**
     * 系统全部站内菜单路径，供前端区分“未知页面”和“无权限页面”。
     */
    public List<String> getAllMenuPaths() {
        Set<String> paths = new LinkedHashSet<String>();
        for (SysMenu menu : menuMapper.selectAll()) {
            String path = menu.getPath();
            if (path != null && path.startsWith("/") && !path.startsWith("//")) {
                paths.add(path);
            }
        }
        return new ArrayList<String>(paths);
    }

    private Set<String> getMenuKeys(List<SysMenu> menus, LoginUser user) {
        if (!isAuthEnabled()) {
            return toMenuKeys(menus);
        }
        if (user == null) {
            return Collections.emptySet();
        }
        if (isAdmin(user)) {
            return toMenuKeys(menus);
        }
        if (user.getRoles() == null || user.getRoles().isEmpty()) {
            return Collections.emptySet();
        }
        Map<String, String> keyById = new HashMap<String, String>(menus.size());
        for (SysMenu menu : menus) {
            keyById.put(menu.getId(), menu.getMenuKey());
        }
        Set<String> roleCodes = new HashSet<String>(user.getRoles());
        Set<String> keys = new LinkedHashSet<String>();
        for (RoleMenuRel rel : roleMapper.selectAllRoleMenus()) {
            if (rel.getRoleCode() != null && roleCodes.contains(rel.getRoleCode())) {
                String key = keyById.get(rel.getMenuId());
                if (key != null) {
                    keys.add(key);
                }
            }
        }
        return keys;
    }

    /**
     * 管理端请求是否放行（按 URI 归属菜单校验角色授权）。
     *
     * <p>控制台壳页面（{@code /manage}）仅要求已登录且至少有一个菜单，
     * 具体模块菜单由前端路由守卫与后端接口校验负责。</p>
     */
    public boolean canAccessManage(ApiRequest request) {
        if (!isAuthEnabled()) {
            return true;
        }
        LoginUser user = tokenService.getCurrentUser(request);
        if (user == null) {
            return false;
        }
        if (isAdmin(user)) {
            return true;
        }
        Set<String> keys = getMenuKeys(user);
        if (keys.isEmpty()) {
            return false;
        }
        String uri = request.getRequestURI();
        // 壳页面仅作为前端路由入口，具体模块仍由下方菜单校验与接口拦截器控制。
        if (isConsoleShell(uri)) {
            return true;
        }
        String menuKey = resolveMenuKey(uri);
        if (menuKey == null) {
            log.warn("[LuckReport-Permission] 管理接口缺少菜单映射，默认拒绝: uri={}, userId={}",
                    uri, user.getId());
            return false;
        }
        // 报表管理页与设计器都会加载 provider 元数据，允许拥有任一菜单的用户读取。
        boolean providerMetadata = uri != null && uri.contains("/designer/load_providers");
        boolean allowed = keys.contains(menuKey)
                || (providerMetadata && keys.contains(MENU_REPORT_MANAGE));
        if (!allowed) {
            log.warn("[LuckReport-Permission] 管理接口菜单授权不足: uri={}, menuKey={}, userId={}",
                    uri, menuKey, user.getId());
        }
        return allowed;
    }

    /**
     * 是否管理控制台壳页面（形如 {@code /luck-report/manage}）。
     */
    private boolean isConsoleShell(String uri) {
        if (uri == null) {
            return false;
        }
        String path = uri.endsWith("/") ? uri.substring(0, uri.length() - 1) : uri;
        return path.endsWith("/manage");
    }

    /**
     * 将请求 URI 归属到菜单编码；无法归属返回 null（默认拒绝）。
     */
    public String resolveMenuKey(String uri) {
        if (uri == null) {
            return null;
        }
        for (String[] rule : URI_MENU_RULES) {
            if (uri.contains(rule[0])) {
                return rule[1];
            }
        }
        // 新增接口未配置菜单映射时按最小权限原则拒绝，避免未经授权便被放行。
        return null;
    }

    private Set<String> toMenuKeys(List<SysMenu> menus) {
        Set<String> keys = new LinkedHashSet<String>();
        for (SysMenu menu : menus) {
            keys.add(menu.getMenuKey());
        }
        return keys;
    }
}