package com.luck.report.web.modules.system.domain.dto;

import lombok.Data;

/**
 * 菜单新增/编辑请求。
 *
 * @author wyg
 * @since 2026-11-27
 */
@Data
public class MenuSaveDTO {

    /**
     * 为空表示新增
     */
    private String id;

    private String menuKey;

    private String menuName;

    /**
     * 父菜单编码；为空表示顶级菜单或菜单分组
     */
    private String parentKey;

    private String path;

    private String icon;

    private Integer sort;

    private Boolean visible;

    private Boolean adminOnly;

    private String target;
}
