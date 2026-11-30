package com.luck.report.web.modules.system.domain.entity;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.luck.report.web.common.domain.entity.DataEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.util.ArrayList;
import java.util.List;

/**
 * 系统用户实体。
 *
 * @author wyg
 * @since 2026-11-27
 */
@Data
@EqualsAndHashCode(callSuper = true)
public class SysUser extends DataEntity<SysUser> {

    /**
     * 登录用户名
     */
    private String username;

    /**
     * 密码（PBKDF2 哈希，不对外输出）
     */
    @JsonIgnore
    private String password;

    /**
     * 昵称
     */
    private String nickname;

    /**
     * 是否启用
     */
    private Boolean enabled;

    /**
     * 关联角色ID列表（非表字段，管理页使用）
     */
    private List<String> roleIds = new ArrayList<>();
}