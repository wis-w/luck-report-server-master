package com.luck.report.web.modules.system.domain.entity;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 用户-角色关系行（查询用）。
 *
 * @author wyg
 * @since 2026-11-27
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class UserRoleRel {

    private String userId;

    private String roleId;
}