package com.luck.report.web.config.properties;

/**
 * 自建登录认证配置项。
 *
 * @author wyg
 * @since 2026-11-27
 */
public class SystemAuthProperties {

    /**
     * JWT HS256 签名密钥，生产环境务必更换。
     */
    private String jwtSecret = "luck-report-default-secret-change-me-0123456789";

    /**
     * 登录令牌有效期（小时）。
     */
    private int tokenExpireHours = 12;

    public String getJwtSecret() {
        return jwtSecret;
    }

    public void setJwtSecret(String jwtSecret) {
        this.jwtSecret = jwtSecret;
    }

    public int getTokenExpireHours() {
        return tokenExpireHours;
    }

    public void setTokenExpireHours(int tokenExpireHours) {
        this.tokenExpireHours = tokenExpireHours;
    }
}