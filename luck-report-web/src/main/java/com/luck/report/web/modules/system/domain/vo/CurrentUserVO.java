package com.luck.report.web.modules.system.domain.vo;

import com.luck.report.web.modules.system.domain.entity.SysMenu;
import lombok.Data;

import java.util.List;

/**
 * 当前登录用户信息（登录响应与 /system/auth/me 共用）。
 *
 * @author wyg
 * @since 2026-11-27
 */
@Data
public class CurrentUserVO {

    private String userId;

    private String username;

    private String nickname;

    /**
     * 是否系统管理员
     */
    private Boolean isAdmin;

    /**
     * 角色编码列表
     */
    private List<String> roles;

    /**
     * 已授权菜单编码列表
     */
    private List<String> menus;

    /**
     * 已授权菜单元数据（含隐藏菜单，供前端动态渲染和路由守卫使用）
     */
    private List<SysMenu> menuItems;

    /**
     * 系统全部站内菜单路径，用于前端识别越权路由
     */
    private List<String> menuPaths;
}