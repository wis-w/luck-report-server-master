package com.luck.report.web.modules.system.service;

import com.luck.report.core.exception.ReportBizException;
import com.luck.report.web.modules.system.domain.dto.MenuSaveDTO;
import com.luck.report.web.modules.system.domain.entity.SysMenu;
import com.luck.report.web.modules.system.mapper.SysMenuMapper;
import com.luck.report.web.security.service.MenuPermissionService;
import org.apache.commons.lang3.StringUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;

/**
 * 系统菜单管理服务。
 *
 * @author wyg
 * @since 2026-11-27
 */
@Service("bean.sysMenuService")
public class SysMenuService {

    private static final Logger log = LoggerFactory.getLogger(SysMenuService.class);

    private final SysMenuMapper menuMapper;
    private final MenuPermissionService menuPermissionService;

    public SysMenuService(@Qualifier("bean.sysMenuMapper") SysMenuMapper menuMapper,
                          @Qualifier("bean.menuPermissionService") MenuPermissionService menuPermissionService) {
        this.menuMapper = menuMapper;
        this.menuPermissionService = menuPermissionService;
    }

    public List<SysMenu> listAll() {
        List<SysMenu> menus = menuMapper.selectAll();
        for (SysMenu menu : menus) {
            menu.setBuiltIn(menuPermissionService.isBuiltInMenuKey(menu.getMenuKey()));
        }
        return menus;
    }

    @Transactional
    public SysMenu save(MenuSaveDTO dto) {
        if (dto == null) {
            throw new ReportBizException("error.auth.menuNotFound");
        }
        boolean creating = StringUtils.isBlank(dto.getId());
        SysMenu menu;
        if (creating) {
            String menuKey = normalizeMenuKey(dto.getMenuKey());
            if (menuMapper.countByMenuKeyExcluding(menuKey, null) > 0) {
                throw new ReportBizException("error.auth.menuKeyExists");
            }
            menu = new SysMenu();
            menu.setId(UUID.randomUUID().toString().replace("-", ""));
            menu.setMenuKey(menuKey);
        } else {
            menu = menuMapper.selectById(dto.getId());
            if (menu == null) {
                throw new ReportBizException("error.auth.menuNotFound");
            }
            // menu_key 是后端权限映射标识，编辑时不允许修改，避免授权关系失效。
        }

        String menuName = StringUtils.trimToNull(dto.getMenuName());
        if (menuName == null) {
            throw new ReportBizException("error.auth.menuNameRequired");
        }
        String parentKey = StringUtils.trimToEmpty(dto.getParentKey());
        if (parentKey.equals(menu.getMenuKey())) {
            throw new ReportBizException("error.auth.menuParentInvalid");
        }
        if (!parentKey.isEmpty() && !menuMapper.selectAllMenuKeys().contains(parentKey)) {
            throw new ReportBizException("error.auth.menuParentNotFound");
        }
        validateParent(menu, parentKey);
        boolean builtIn = menuPermissionService.isBuiltInMenuKey(menu.getMenuKey());
        String path;
        String target;
        if (builtIn && !creating) {
            // 内置页面路由由后端模块提供，禁止通过管理页改成不存在的地址。
            path = menu.getPath();
            target = menu.getTarget();
        } else {
            path = StringUtils.trimToEmpty(dto.getPath());
            target = StringUtils.defaultIfBlank(dto.getTarget(), "_self").trim();
            if (path.isEmpty()) {
                // 空路径表示分组节点，只负责展示子菜单，不参与路由跳转。
                target = "_self";
            } else {
                validatePath(path);
                if (!"_self".equals(target) && !"_blank".equals(target)) {
                    throw new ReportBizException("error.auth.menuTargetInvalid");
                }
            }
        }
        String icon = StringUtils.defaultIfBlank(dto.getIcon(), "icon-menu").trim();
        if (!icon.matches("[a-zA-Z0-9_-]{1,64}")) {
            throw new ReportBizException("error.auth.menuIconInvalid");
        }

        menu.setMenuName(menuName);
        menu.setParentKey(parentKey);
        menu.setPath(path);
        menu.setIcon(icon);
        menu.setSort(dto.getSort() == null ? 0 : dto.getSort());
        menu.setVisible(dto.getVisible() == null ? Boolean.TRUE : dto.getVisible());
        menu.setAdminOnly(dto.getAdminOnly() == null ? Boolean.FALSE : dto.getAdminOnly());
        menu.setTarget(target);
        menu.setBuiltIn(builtIn);

        if (creating) {
            menuMapper.insert(menu);
        } else {
            menuMapper.update(menu);
        }
        log.info("[LuckReport-Menu] 保存菜单成功: menuId={}, menuKey={}, parentKey={}, creating={}",
                menu.getId(), menu.getMenuKey(), menu.getParentKey(), creating);
        return menu;
    }

    @Transactional
    public void delete(String id) {
        if (StringUtils.isBlank(id)) {
            throw new ReportBizException("error.auth.menuNotFound");
        }
        SysMenu menu = menuMapper.selectById(id);
        if (menu == null) {
            throw new ReportBizException("error.auth.menuNotFound");
        }
        if (menuPermissionService.isBuiltInMenuKey(menu.getMenuKey())) {
            throw new ReportBizException("error.auth.menuBuiltInCannotDelete");
        }
        if (menuMapper.countByParentKey(menu.getMenuKey()) > 0) {
            throw new ReportBizException("error.auth.menuHasChildren");
        }
        // 自定义菜单可以删除，先清理角色授权关系，避免留下无效菜单ID。
        menuMapper.deleteRoleMenusByMenuId(id);
        menuMapper.deleteById(id);
        log.info("[LuckReport-Menu] 删除菜单及角色授权成功: menuId={}, menuKey={}", id, menu.getMenuKey());
    }

    private void validateParent(SysMenu menu, String parentKey) {
        if (parentKey.isEmpty()) {
            return;
        }
        List<SysMenu> allMenus = menuMapper.selectAll();
        String cursor = parentKey;
        Set<String> visited = new HashSet<String>();
        // 沿父节点向上追溯，遇到当前菜单说明会形成环；visited 用于防御异常数据中的循环引用。
        while (!cursor.isEmpty() && visited.add(cursor)) {
            if (cursor.equals(menu.getMenuKey())) {
                log.warn("[LuckReport-Menu] 菜单父节点校验失败，可能形成循环: menuId={}, menuKey={}, parentKey={}",
                        menu.getId(), menu.getMenuKey(), parentKey);
                throw new ReportBizException("error.auth.menuParentInvalid");
            }
            SysMenu parent = null;
            for (SysMenu candidate : allMenus) {
                if (cursor.equals(candidate.getMenuKey())) {
                    parent = candidate;
                    break;
                }
            }
            cursor = parent == null || parent.getParentKey() == null ? "" : parent.getParentKey();
        }
    }

    private String normalizeMenuKey(String menuKey) {
        String normalized = StringUtils.trimToEmpty(menuKey).toLowerCase(Locale.ROOT);
        if (!normalized.matches("[a-z][a-z0-9_]{0,63}")) {
            throw new ReportBizException("error.auth.menuKeyInvalid");
        }
        return normalized;
    }

    private void validatePath(String path) {
        if (path.startsWith("/")) {
            if (path.startsWith("//") || path.contains("..")) {
                throw new ReportBizException("error.auth.menuPathInvalid");
            }
            return;
        }
        if (!path.startsWith("http://") && !path.startsWith("https://")) {
            throw new ReportBizException("error.auth.menuPathInvalid");
        }
    }
}
