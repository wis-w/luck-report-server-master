package com.luck.report.web.modules.system.mapper;

import com.luck.report.jdbc.Param;
import com.luck.report.web.modules.system.domain.entity.SysUser;
import com.luck.report.web.modules.system.domain.entity.UserRoleRel;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 系统用户 Mapper。
 *
 * @author wyg
 * @since 2026-11-27
 */
public interface SysUserMapper {

    List<SysUser> selectList();

    SysUser selectById(@Param("id") String id);

    SysUser selectByUsername(@Param("username") String username);

    int countByUsernameExcluding(@Param("username") String username,
                                 @Param("excludeId") String excludeId);

    int insert(SysUser user);

    int update(SysUser user);

    int updatePassword(@Param("id") String id,
                       @Param("password") String password,
                       @Param("updateBy") String updateBy,
                       @Param("updateTime") LocalDateTime updateTime);

    int deleteById(@Param("id") String id,
                   @Param("updateBy") String updateBy,
                   @Param("updateTime") LocalDateTime updateTime);

    int deleteUserRoles(@Param("userId") String userId);

    int insertUserRole(@Param("userId") String userId,
                       @Param("roleId") String roleId);

    List<UserRoleRel> selectAllUserRoles();
}