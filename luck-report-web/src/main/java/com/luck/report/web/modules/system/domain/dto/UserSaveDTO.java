package com.luck.report.web.modules.system.domain.dto;

import lombok.Data;

import java.util.List;

/**
 * 用户新增/编辑请求。
 *
 * @author wyg
 * @since 2026-11-27
 */
@Data
public class UserSaveDTO {

    /**
     * 为空表示新增
     */
    private String id;

    private String username;

    /**
     * 新增时必填；编辑时忽略（改密码走重置接口）
     */
    private String password;

    private String nickname;

    private Boolean enabled;

    private List<String> roleIds;
}