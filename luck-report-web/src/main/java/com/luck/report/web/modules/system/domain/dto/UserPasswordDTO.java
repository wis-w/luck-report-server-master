package com.luck.report.web.modules.system.domain.dto;

import lombok.Data;

/**
 * 当前登录用户修改密码请求。
 *
 * @author wyg
 * @since 2026-11-27
 */
@Data
public class UserPasswordDTO {

    private String oldPassword;

    private String newPassword;
}
