package com.luck.report.web.modules.system.domain.entity;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 角色-菜单关系行（查询用）。
 *
 * @author wyg
 * @since 2026-11-27
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class RoleMenuRel {

    private String roleId;

    private String menuId;

    /**
     * 角色编码（联表查询附带）
     */
    private String roleCode;
}