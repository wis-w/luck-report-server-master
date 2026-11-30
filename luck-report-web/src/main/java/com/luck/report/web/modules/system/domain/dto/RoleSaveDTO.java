package com.luck.report.web.modules.system.domain.dto;

import lombok.Data;

import java.util.List;

/**
 * 角色新增/编辑请求。
 *
 * @author wyg
 * @since 2026-11-27
 */
@Data
public class RoleSaveDTO {

    /**
     * 为空表示新增
     */
    private String id;

    private String roleCode;

    private String roleName;

    private Boolean admin;

    private List<String> menuIds;
}