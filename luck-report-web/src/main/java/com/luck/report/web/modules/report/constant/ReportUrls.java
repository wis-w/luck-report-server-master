package com.luck.report.web.modules.report.constant;

/**
 * 报表 URL 路径常量。
 *
 * @author luck-report
 * @since 1.2.0
 */
public final class ReportUrls {

    /**
     * 管理端路径段（设计器/管理/配置等，需 admin 角色）。
     */
    private static final String[] MANAGE_URLS = {
            "/welcome", "/manage", "/designer", "/datasource", "/report_dataset", "/report_datasource",
            "/model_config", "/business_knowledge", "/agent_knowledge", "/agent_rule",
            "/agent/trace", "/vector", "/role", "/chat", "/sessions", "/import",
            "/system_console"
    };

    /**
     * 预览/导出路径段（报表预览/PDF/Excel 等，需报表授权）。
     */
    private static final String[] PREVIEW_URLS = {
            "/preview", "/html", "/chart", "/excel", "/excel97",
            "/pdf", "/word", "/image"
    };

    /**
     * 系统管理接口路径段（用户/角色/菜单维护，需系统管理员）。
     */
    private static final String[] SYSTEM_URLS = {
            "/system"
    };

    /**
     * 控制台 HTML 页面（仅页面本身放行，页面内数据接口仍由拦截器校验）。
     */
    private static final String[] CONSOLE_PAGES = {
            "/welcome", "/manage", "/designer", "/datasource", "/dataset", "/model_config",
            "/role", "/business_knowledge", "/agent_knowledge", "/agent_rule",
            "/system_console"
    };

    /**
     * Request attribute key
     */
    public static final String ATTR_ANONYMOUS_REPORT = "luck-report.anonymousReport";

    private ReportUrls() {
    }

    /**
     * 生成管理端 pathPattern 数组。
     */
    public static String[] managePathPatterns(String prefix) {
        return buildPathPatterns(prefix, MANAGE_URLS);
    }

    /**
     * 生成预览端 pathPattern 数组。
     */
    public static String[] previewPathPatterns(String prefix) {
        return buildPathPatterns(prefix, PREVIEW_URLS);
    }

    /**
     * 生成系统管理接口 pathPattern 数组。
     */
    public static String[] systemPathPatterns(String prefix) {
        return buildPathPatterns(prefix, SYSTEM_URLS);
    }

    /**
     * 生成控制台 HTML 页面 pathPattern 数组（精确匹配，不含子路径）。
     */
    public static String[] consolePagePatterns(String prefix) {
        String[] patterns = new String[CONSOLE_PAGES.length];
        for (int i = 0; i < CONSOLE_PAGES.length; i++) {
            patterns[i] = "/" + prefix + CONSOLE_PAGES[i];
        }
        return patterns;
    }

    /**
     * 判断给定 URI 是否属于管理端路径。
     */
    public static boolean isManagePath(String uri) {
        return matchUri(uri, MANAGE_URLS);
    }

    /**
     * 判断给定 URI 是否属于预览/导出路径。
     */
    public static boolean isPreviewPath(String uri) {
        return matchUri(uri, PREVIEW_URLS);
    }

    private static String[] buildPathPatterns(String prefix, String[] segments) {
        String[] patterns = new String[segments.length];
        for (int i = 0; i < segments.length; i++) {
            patterns[i] = "/" + prefix + segments[i] + "/**";
        }
        return patterns;
    }

    private static boolean matchUri(String uri, String[] segments) {
        if (uri == null) {
            return false;
        }
        for (String segment : segments) {
            if (uri.contains(segment + "/") || uri.endsWith(segment)) {
                return true;
            }
        }
        return false;
    }
}
