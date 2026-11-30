package com.luck.report.web.modules.system.domain.dto;

import lombok.Data;

/**
 * 登录请求。
 *
 * @author wyg
 * @since 2026-11-27
 */
@Data
public class LoginDTO {

    private String username;

    private String password;
}