package com.luck.report.web.modules.system.mapper;

import com.luck.report.jdbc.Param;
import com.luck.report.web.modules.system.domain.entity.SysMenu;

import java.util.List;

/**
 * 系统菜单 Mapper。
 *
 * @author wyg
 * @since 2026-11-27
 */
public interface SysMenuMapper {

    List<SysMenu> selectAll();

    List<String> selectAllMenuKeys();

    SysMenu selectById(@Param("id") String id);

    SysMenu selectByMenuKey(@Param("menuKey") String menuKey);

    Integer selectMaxSortByParentKey(@Param("parentKey") String parentKey);

    int countByMenuKeyExcluding(@Param("menuKey") String menuKey,
                                @Param("excludeId") String excludeId);

    int countByParentKey(@Param("parentKey") String parentKey);

    int insert(SysMenu menu);

    int update(SysMenu menu);

    int deleteById(@Param("id") String id);

    int deleteRoleMenusByMenuId(@Param("menuId") String menuId);
}