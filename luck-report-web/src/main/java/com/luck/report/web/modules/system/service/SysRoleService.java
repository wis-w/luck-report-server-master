package com.luck.report.web.modules.system.service;

import com.luck.report.core.exception.ReportBizException;
import com.luck.report.web.modules.system.domain.dto.RoleSaveDTO;
import com.luck.report.web.modules.system.domain.entity.RoleMenuRel;
import com.luck.report.web.modules.system.domain.entity.SysRole;
import com.luck.report.web.modules.system.domain.vo.CurrentUserVO;
import com.luck.report.web.modules.system.mapper.SysRoleMapper;
import org.apache.commons.lang3.StringUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * 系统角色管理服务。
 *
 * @author wyg
 * @since 2026-11-27
 */
@Service("bean.sysRoleService")
public class SysRoleService {

    private static final Logger log = LoggerFactory.getLogger(SysRoleService.class);

    private final SysRoleMapper roleMapper;
    private final AuthService authService;

    public SysRoleService(@Qualifier("bean.sysRoleMapper") SysRoleMapper roleMapper,
                          @Qualifier("bean.systemAuthService") AuthService authService) {
        this.roleMapper = roleMapper;
        this.authService = authService;
    }

    public List<SysRole> listAll() {
        List<SysRole> roles = roleMapper.selectList();
        Map<String, List<String>> menuIdsByRole = new HashMap<String, List<String>>();
        for (RoleMenuRel rel : roleMapper.selectAllRoleMenus()) {
            List<String> menuIds = menuIdsByRole.get(rel.getRoleId());
            if (menuIds == null) {
                menuIds = new ArrayList<String>();
                menuIdsByRole.put(rel.getRoleId(), menuIds);
            }
            menuIds.add(rel.getMenuId());
        }
        for (SysRole role : roles) {
            List<String> menuIds = menuIdsByRole.get(role.getId());
            role.setMenuIds(menuIds == null ? Collections.<String>emptyList() : menuIds);
        }
        return roles;
    }

    public SysRole save(RoleSaveDTO dto) {
        if (dto == null || StringUtils.isBlank(dto.getRoleCode())) {
            throw new ReportBizException("error.auth.roleCodeRequired");
        }
        String roleCode = dto.getRoleCode().trim();
        boolean creating = StringUtils.isBlank(dto.getId());
        if (roleMapper.countByRoleCodeExcluding(roleCode, creating ? null : dto.getId()) > 0) {
            throw new ReportBizException("error.auth.roleCodeExists");
        }
        LocalDateTime now = LocalDateTime.now();
        String operator = currentUserId();
        SysRole role;
        if (creating) {
            role = new SysRole();
            role.setId(UUID.randomUUID().toString().replace("-", ""));
            role.setCreateBy(operator);
            role.setCreateTime(now);
        } else {
            role = roleMapper.selectById(dto.getId());
            if (role == null) {
                throw new ReportBizException("error.auth.roleNotFound");
            }
            // 禁止移除最后一个管理员角色，否则系统将无人可执行管理操作。
            if (Boolean.TRUE.equals(role.getAdmin()) && Boolean.FALSE.equals(dto.getAdmin())
                    && roleMapper.countOtherAdminRoles(role.getId()) == 0) {
                log.warn("[LuckReport-Role] 拒绝移除最后一个管理员角色: roleId={}, roleCode={}",
                        role.getId(), role.getRoleCode());
                throw new ReportBizException("error.auth.lastAdminRole");
            }
            role.setUpdateBy(operator);
            role.setUpdateTime(now);
        }
        role.setRoleCode(roleCode);
        role.setRoleName(StringUtils.defaultIfBlank(dto.getRoleName(), roleCode));
        role.setAdmin(dto.getAdmin() == null ? Boolean.FALSE : dto.getAdmin());

        if (creating) {
            roleMapper.insert(role);
        } else {
            roleMapper.update(role);
        }
        if (dto.getMenuIds() != null) {
            // 角色菜单为全量覆盖，先清除旧授权可避免取消的菜单残留。
            roleMapper.deleteRoleMenus(role.getId());
            for (String menuId : dto.getMenuIds()) {
                if (StringUtils.isNotBlank(menuId)) {
                    roleMapper.insertRoleMenu(role.getId(), menuId);
                }
            }
        }
        role.setMenuIds(dto.getMenuIds() == null ? Collections.<String>emptyList() : dto.getMenuIds());
        log.info("[LuckReport-Role] 保存角色成功: roleId={}, roleCode={}, admin={}, creating={}, menuCount={}",
                role.getId(), role.getRoleCode(), role.getAdmin(), creating,
                role.getMenuIds() == null ? 0 : role.getMenuIds().size());
        return role;
    }

    public void delete(String id) {
        if (StringUtils.isBlank(id)) {
            throw new ReportBizException("error.auth.roleNotFound");
        }
        SysRole role = roleMapper.selectById(id);
        if (role == null) {
            throw new ReportBizException("error.auth.roleNotFound");
        }
        // 与移除管理员标志保持一致，最后一个管理员角色不可删除。
        if (Boolean.TRUE.equals(role.getAdmin()) && roleMapper.countOtherAdminRoles(id) == 0) {
            log.warn("[LuckReport-Role] 拒绝删除最后一个管理员角色: roleId={}, roleCode={}",
                    id, role.getRoleCode());
            throw new ReportBizException("error.auth.lastAdminRole");
        }
        // 角色关系采用物理删除，避免软删除角色继续占用菜单和用户关联。
        roleMapper.deleteRoleMenus(id);
        roleMapper.deleteUserRolesByRoleId(id);
        roleMapper.deleteById(id, currentUserId(), LocalDateTime.now());
        log.info("[LuckReport-Role] 删除角色成功: roleId={}, roleCode={}, operatorId={}",
                id, role.getRoleCode(), currentUserId());
    }

    private String currentUserId() {
        try {
            CurrentUserVO current = authService.currentUser();
            return current == null ? null : current.getUserId();
        } catch (Exception e) {
            return null;
        }
    }
}