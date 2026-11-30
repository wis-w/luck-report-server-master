package com.luck.report.web.modules.system.domain.entity;

import com.luck.report.web.common.domain.entity.DataEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.util.ArrayList;
import java.util.List;

/**
 * 系统角色实体。
 *
 * @author wyg
 * @since 2026-11-27
 */
@Data
@EqualsAndHashCode(callSuper = true)
public class SysRole extends DataEntity<SysRole> {

    /**
     * 角色编码（与 luck_report_role.role_code 对应）
     */
    private String roleCode;

    /**
     * 角色名称
     */
    private String roleName;

    /**
     * 是否系统管理员（拥有全部菜单与系统管理权限）
     */
    private Boolean admin;

    /**
     * 已授权菜单ID列表（非表字段，管理页使用）
     */
    private List<String> menuIds = new ArrayList<>();
}