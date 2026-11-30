package com.luck.report.web.modules.system.service;

import com.luck.report.core.exception.ReportBizException;
import com.luck.report.web.modules.system.domain.dto.PasswordResetDTO;
import com.luck.report.web.modules.system.domain.dto.UserSaveDTO;
import com.luck.report.web.modules.system.domain.entity.SysUser;
import com.luck.report.web.modules.system.domain.entity.UserRoleRel;
import com.luck.report.web.modules.system.domain.vo.CurrentUserVO;
import com.luck.report.web.modules.system.mapper.SysUserMapper;
import com.luck.report.web.security.utils.PasswordUtils;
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
 * 系统用户管理服务。
 *
 * @author wyg
 * @since 2026-11-27
 */
@Service("bean.sysUserService")
public class SysUserService {

    private static final Logger log = LoggerFactory.getLogger(SysUserService.class);

    private static final int MIN_PASSWORD_LENGTH = 6;

    private final SysUserMapper userMapper;
    private final AuthService authService;

    public SysUserService(@Qualifier("bean.sysUserMapper") SysUserMapper userMapper,
                          @Qualifier("bean.systemAuthService") AuthService authService) {
        this.userMapper = userMapper;
        this.authService = authService;
    }

    public List<SysUser> listAll() {
        List<SysUser> users = userMapper.selectList();
        Map<String, List<String>> roleIdsByUser = new HashMap<String, List<String>>();
        for (UserRoleRel rel : userMapper.selectAllUserRoles()) {
            List<String> roleIds = roleIdsByUser.get(rel.getUserId());
            if (roleIds == null) {
                roleIds = new ArrayList<String>();
                roleIdsByUser.put(rel.getUserId(), roleIds);
            }
            roleIds.add(rel.getRoleId());
        }
        for (SysUser user : users) {
            List<String> roleIds = roleIdsByUser.get(user.getId());
            user.setRoleIds(roleIds == null ? Collections.<String>emptyList() : roleIds);
        }
        return users;
    }

    public SysUser save(UserSaveDTO dto) {
        if (dto == null || StringUtils.isBlank(dto.getUsername())) {
            throw new ReportBizException("error.auth.usernameRequired");
        }
        String username = dto.getUsername().trim();
        boolean creating = StringUtils.isBlank(dto.getId());
        if (userMapper.countByUsernameExcluding(username, creating ? null : dto.getId()) > 0) {
            throw new ReportBizException("error.auth.usernameExists");
        }
        LocalDateTime now = LocalDateTime.now();
        String operator = currentUserId();
        SysUser user;
        if (creating) {
            if (StringUtils.isBlank(dto.getPassword()) || dto.getPassword().length() < MIN_PASSWORD_LENGTH) {
                throw new ReportBizException("error.auth.passwordTooShort");
            }
            user = new SysUser();
            user.setId(UUID.randomUUID().toString().replace("-", ""));
            user.setPassword(PasswordUtils.hash(dto.getPassword()));
            user.setCreateBy(operator);
            user.setCreateTime(now);
        } else {
            user = userMapper.selectById(dto.getId());
            if (user == null) {
                throw new ReportBizException("error.auth.userNotFound");
            }
            // 防止管理员在编辑页面误禁用自己，导致当前会话无法继续管理系统。
            if (Boolean.FALSE.equals(dto.getEnabled()) && user.getId().equals(operator)) {
                throw new ReportBizException("error.auth.cannotOperateSelf");
            }
            user.setUpdateBy(operator);
            user.setUpdateTime(now);
        }
        user.setUsername(username);
        user.setNickname(StringUtils.defaultIfBlank(dto.getNickname(), username));
        user.setEnabled(dto.getEnabled() == null ? Boolean.TRUE : dto.getEnabled());

        if (creating) {
            userMapper.insert(user);
        } else {
            userMapper.update(user);
        }
        if (dto.getRoleIds() != null) {
            // 用户角色为全量覆盖，编辑时先清除旧关联再写入新授权。
            userMapper.deleteUserRoles(user.getId());
            for (String roleId : dto.getRoleIds()) {
                if (StringUtils.isNotBlank(roleId)) {
                    userMapper.insertUserRole(user.getId(), roleId);
                }
            }
        }
        user.setRoleIds(dto.getRoleIds() == null ? Collections.<String>emptyList() : dto.getRoleIds());
        log.info("[LuckReport-User] 保存用户成功: userId={}, username={}, creating={}, roleCount={}",
                user.getId(), user.getUsername(), creating,
                user.getRoleIds() == null ? 0 : user.getRoleIds().size());
        return user;
    }

    public void resetPassword(PasswordResetDTO dto) {
        if (dto == null || StringUtils.isBlank(dto.getUserId())) {
            throw new ReportBizException("error.auth.userNotFound");
        }
        if (StringUtils.isBlank(dto.getPassword()) || dto.getPassword().length() < MIN_PASSWORD_LENGTH) {
            throw new ReportBizException("error.auth.passwordTooShort");
        }
        SysUser user = userMapper.selectById(dto.getUserId());
        if (user == null) {
            throw new ReportBizException("error.auth.userNotFound");
        }
        userMapper.updatePassword(user.getId(), PasswordUtils.hash(dto.getPassword()),
                currentUserId(), LocalDateTime.now());
        log.info("[LuckReport-User] 重置用户密码成功: userId={}, operatorId={}", user.getId(), currentUserId());
    }

    public void delete(String id) {
        if (StringUtils.isBlank(id)) {
            throw new ReportBizException("error.auth.userNotFound");
        }
        // 禁止删除当前登录账号，避免误操作导致自身会话失效。
        if (id.equals(currentUserId())) {
            throw new ReportBizException("error.auth.cannotOperateSelf");
        }
        userMapper.deleteUserRoles(id);
        userMapper.deleteById(id, currentUserId(), LocalDateTime.now());
        log.info("[LuckReport-User] 删除用户成功: userId={}, operatorId={}", id, currentUserId());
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