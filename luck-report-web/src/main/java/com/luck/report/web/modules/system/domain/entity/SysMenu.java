package com.luck.report.web.modules.system.domain.entity;

import com.luck.report.web.common.domain.entity.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 系统菜单实体。
 *
 * @author wyg
 * @since 2026-11-27
 */
@Data
@EqualsAndHashCode(callSuper = true)
public class SysMenu extends BaseEntity<SysMenu> {

    /**
     * 菜单编码（对应后端功能模块）
     */
    private String menuKey;

    /**
     * 菜单名称
     */
    private String menuName;

    /**
     * 父菜单编码；为空表示顶级菜单或菜单分组
     */
    private String parentKey;

    /**
     * 菜单路径：站内路由或 http(s) 外部链接；分组菜单可为空
     */
    private String path;

    /**
     * 图标类名（不含 iconfont 前缀）
     */
    private String icon;

    /**
     * 排序，数值越小越靠前
     */
    private Integer sort;

    /**
     * 是否在侧栏显示
     */
    private Boolean visible;

    /**
     * 是否仅系统管理员可见
     */
    private Boolean adminOnly;

    /**
     * 打开方式：_self / _blank
     */
    private String target;

    /**
     * 是否内置菜单（非表字段，内置菜单不允许删除）
     */
    private Boolean builtIn;
}