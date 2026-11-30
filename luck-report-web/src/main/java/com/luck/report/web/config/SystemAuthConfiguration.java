package com.luck.report.web.config;

import com.luck.report.web.config.properties.SystemAuthProperties;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * 自建登录认证配置装配入口。
 *
 * @author wyg
 * @since 2026-11-27
 */
@Configuration
public class SystemAuthConfiguration {

    /**
     * 绑定 {@code luck-report.system.*}。
     */
    @Bean(name = "bean.systemAuthProperties")
    @ConfigurationProperties(prefix = "luck-report.system")
    public SystemAuthProperties systemAuthProperties() {
        return new SystemAuthProperties();
    }
}