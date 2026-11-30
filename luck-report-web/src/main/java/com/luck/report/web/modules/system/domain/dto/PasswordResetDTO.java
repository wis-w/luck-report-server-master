package com.luck.report.web.modules.system.domain.dto;

import lombok.Data;

/**
 * 重置密码请求。
 *
 * @author wyg
 * @since 2026-11-27
 */
@Data
public class PasswordResetDTO {

    private String userId;

    private String password;
}