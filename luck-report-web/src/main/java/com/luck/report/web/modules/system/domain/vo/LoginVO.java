package com.luck.report.web.modules.system.domain.vo;

import lombok.Data;

/**
 * 登录响应。
 *
 * @author wyg
 * @since 2026-11-27
 */
@Data
public class LoginVO {

    private String token;

    /**
     * 有效期（秒）
     */
    private Long expiresIn;

    private CurrentUserVO user;
}