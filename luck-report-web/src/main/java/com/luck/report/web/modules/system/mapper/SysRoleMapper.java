package com.luck.report.web.modules.system.mapper;

import com.luck.report.jdbc.Param;
import com.luck.report.web.modules.system.domain.entity.RoleMenuRel;
import com.luck.report.web.modules.system.domain.entity.SysRole;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 系统角色 Mapper。
 *
 * @author wyg
 * @since 2026-11-27
 */
public interface SysRoleMapper {

    List<SysRole> selectList();

    SysRole selectById(@Param("id") String id);

    SysRole selectByRoleCode(@Param("roleCode") String roleCode);

    int countByRoleCodeExcluding(@Param("roleCode") String roleCode,
                                 @Param("excludeId") String excludeId);

    int countOtherAdminRoles(@Param("excludeRoleId") String excludeRoleId);

    int insert(SysRole role);

    int update(SysRole role);

    int deleteById(@Param("id") String id,
                   @Param("updateBy") String updateBy,
                   @Param("updateTime") LocalDateTime updateTime);

    int deleteRoleMenus(@Param("roleId") String roleId);

    int insertRoleMenu(@Param("roleId") String roleId,
                       @Param("menuId") String menuId);

    int deleteUserRolesByRoleId(@Param("roleId") String roleId);

    List<String> selectRoleCodesByUserId(@Param("userId") String userId);

    List<RoleMenuRel> selectAllRoleMenus();
}