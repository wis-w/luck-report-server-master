package com.luck.report.web.config;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import com.luck.report.web.modules.report.service.ReportPreviewMenuService;

/**
 * 菜单元数据表幂等升级。
 *
 * <p>兼容已经初始化过旧版权限表的数据库，启动时自动补齐菜单路径、图标和显示控制字段。</p>
 *
 * @author wyg
 * @since 2026-11-27
 */
@Component
public class MenuSchemaMigration implements ApplicationRunner {

    private static final Logger logger = LoggerFactory.getLogger(MenuSchemaMigration.class);

    private final JdbcTemplate jdbcTemplate;
    private final ReportPreviewMenuService reportPreviewMenuService;

    public MenuSchemaMigration(JdbcTemplate jdbcTemplate,
                               ReportPreviewMenuService reportPreviewMenuService) {
        this.jdbcTemplate = jdbcTemplate;
        this.reportPreviewMenuService = reportPreviewMenuService;
    }

    @Override
    public void run(ApplicationArguments args) {
        if (!tableExists()) {
            logger.warn("[LuckReport-Menu] luck_sys_menu 不存在，请先执行数据库初始化脚本");
            return;
        }
        addColumnIfAbsent("parent_key", "VARCHAR(64) NOT NULL DEFAULT '' AFTER menu_name");
        addColumnIfAbsent("path", "VARCHAR(255) NOT NULL DEFAULT '' AFTER parent_key");
        addColumnIfAbsent("icon", "VARCHAR(64) NOT NULL DEFAULT 'icon-menu' AFTER path");
        addColumnIfAbsent("visible", "TINYINT(1) NOT NULL DEFAULT 1 AFTER icon");
        addColumnIfAbsent("admin_only", "TINYINT(1) NOT NULL DEFAULT 0 AFTER visible");
        addColumnIfAbsent("target", "VARCHAR(16) NOT NULL DEFAULT '_self' AFTER admin_only");
        logger.debug("[LuckReport-Menu] 开始修复内置菜单元数据");
        fillBuiltInMenuMetadata();
        logger.debug("[LuckReport-Menu] 内置菜单元数据修复完成，开始回填报表预览菜单");
        reportPreviewMenuService.backfill();
        logger.info("[LuckReport-Menu] 菜单元数据检查完成");
    }

    private boolean tableExists() {
        Integer count = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM information_schema.tables "
                        + "WHERE table_schema = DATABASE() AND table_name = 'luck_sys_menu'",
                Integer.class);
        return count != null && count > 0;
    }

    private void addColumnIfAbsent(String column, String definition) {
        Integer count = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM information_schema.columns "
                        + "WHERE table_schema = DATABASE() AND table_name = 'luck_sys_menu' AND column_name = ?",
                Integer.class, column);
        if (count != null && count > 0) {
            return;
        }
        // column 与 definition 均为代码内常量，不拼接外部输入。
        jdbcTemplate.execute("ALTER TABLE luck_sys_menu ADD COLUMN " + column + " " + definition);
        logger.info("[LuckReport-Menu] 已补充菜单字段: column={}", column);
    }

    private void fillBuiltInMenuMetadata() {
        logger.debug("[LuckReport-Menu] 更新内置菜单父级关系");
        jdbcTemplate.update(
                "UPDATE luck_sys_menu SET parent_key = CASE menu_key "
                        + "WHEN 'report_manage' THEN 'report_group' "
                        + "WHEN 'designer' THEN 'report_group' "
                        + "WHEN 'role' THEN 'report_group' "
                        + "WHEN 'datasource' THEN 'data_group' "
                        + "WHEN 'dataset' THEN 'data_group' "
                        + "WHEN 'model_config' THEN 'data_group' "
                        + "WHEN 'agent_rule' THEN 'ai_group' "
                        + "WHEN 'business_knowledge' THEN 'ai_group' "
                        + "WHEN 'agent_knowledge' THEN 'ai_group' "
                        + "WHEN 'system_user' THEN 'system_console' "
                        + "WHEN 'system_role' THEN 'system_console' "
                        + "WHEN 'system_menu' THEN 'system_console' "
                        + "ELSE parent_key END WHERE parent_key IS NULL OR parent_key = ''");
        jdbcTemplate.update(
                "UPDATE luck_sys_menu SET path = CASE menu_key "
                        + "WHEN 'report_manage' THEN '/manage' "
                        + "WHEN 'datasource' THEN '/datasource' "
                        + "WHEN 'dataset' THEN '/dataset' "
                        + "WHEN 'model_config' THEN '/model_config' "
                        + "WHEN 'agent_rule' THEN '/agent_rule' "
                        + "WHEN 'business_knowledge' THEN '/business_knowledge' "
                        + "WHEN 'agent_knowledge' THEN '/agent_knowledge' "
                        + "WHEN 'role' THEN '/role' "
                        + "WHEN 'designer' THEN '/designer' "
                        + "WHEN 'system_console' THEN '/system_console' "
                        + "WHEN 'system_user' THEN '/system_console/users' "
                        + "WHEN 'system_role' THEN '/system_console/roles' "
                        + "WHEN 'system_menu' THEN '/system_console/menus' "
                        + "ELSE path END WHERE path IS NULL OR path = ''");
        jdbcTemplate.update(
                "UPDATE luck_sys_menu SET icon = CASE menu_key "
                        + "WHEN 'report_manage' THEN 'icon-report-manage' "
                        + "WHEN 'datasource' THEN 'icon-datasource-line' "
                        + "WHEN 'dataset' THEN 'icon-dataset-line' "
                        + "WHEN 'model_config' THEN 'icon-settings' "
                        + "WHEN 'agent_rule' THEN 'icon-rule' "
                        + "WHEN 'business_knowledge' THEN 'icon-biz-knowledge' "
                        + "WHEN 'agent_knowledge' THEN 'icon-report-knowledge' "
                        + "WHEN 'role' THEN 'icon-lock' "
                        + "WHEN 'designer' THEN 'icon-form-design' "
                        + "WHEN 'system_console' THEN 'icon-settings' "
                        + "WHEN 'system_user' THEN 'icon-report-manage' "
                        + "WHEN 'system_role' THEN 'icon-lock' "
                        + "WHEN 'system_menu' THEN 'icon-settings' "
                        + "ELSE icon END WHERE icon IS NULL OR icon = ''");
        jdbcTemplate.update(
                "UPDATE luck_sys_menu SET sort = CASE menu_key "
                        + "WHEN 'datasource' THEN 10 WHEN 'dataset' THEN 20 WHEN 'model_config' THEN 30 "
                        + "WHEN 'agent_rule' THEN 10 WHEN 'business_knowledge' THEN 20 WHEN 'agent_knowledge' THEN 30 "
                        + "WHEN 'designer' THEN 20 WHEN 'role' THEN 30 ELSE sort END "
                        + "WHERE (menu_key = 'datasource' AND sort = 20) OR (menu_key = 'dataset' AND sort = 30) "
                        + "OR (menu_key = 'model_config' AND sort = 40) OR (menu_key = 'agent_rule' AND sort = 50) "
                        + "OR (menu_key = 'business_knowledge' AND sort = 60) OR (menu_key = 'agent_knowledge' AND sort = 70) "
                        + "OR (menu_key = 'designer' AND sort = 90) OR (menu_key = 'role' AND sort = 80)");
        jdbcTemplate.update(
                "UPDATE luck_sys_menu SET icon = CASE menu_key "
                        + "WHEN 'report_manage' THEN 'icon-report-manage' "
                        + "WHEN 'datasource' THEN 'icon-datasource-line' "
                        + "WHEN 'dataset' THEN 'icon-dataset-line' "
                        + "WHEN 'model_config' THEN 'icon-settings' "
                        + "WHEN 'agent_rule' THEN 'icon-rule' "
                        + "WHEN 'business_knowledge' THEN 'icon-biz-knowledge' "
                        + "WHEN 'agent_knowledge' THEN 'icon-report-knowledge' "
                        + "WHEN 'role' THEN 'icon-lock' "
                        + "WHEN 'designer' THEN 'icon-form-design' "
                        + "WHEN 'system_user' THEN 'icon-report-manage' "
                        + "WHEN 'system_role' THEN 'icon-lock' "
                        + "WHEN 'system_menu' THEN 'icon-settings' "
                        + "ELSE icon END WHERE icon = 'icon-menu' OR icon = 'icon-user' OR icon = 'icon-role'");
        // INSERT IGNORE 保证重复启动不会重复创建分组或系统管理菜单。
        jdbcTemplate.update(
                "INSERT IGNORE INTO luck_sys_menu "
                        + "(id, menu_key, menu_name, parent_key, path, icon, sort, visible, admin_only, target) VALUES "
                        + "('report_group', 'report_group', '报表中心', '', '', 'icon-report-manage', 10, 1, 0, '_self'), "
                        + "('data_group', 'data_group', '数据与模型', '', '', 'icon-datasource-line', 20, 1, 0, '_self'), "
                        + "('ai_group', 'ai_group', '智能与知识', '', '', 'icon-rule', 30, 1, 0, '_self')");
        jdbcTemplate.update(
                "INSERT IGNORE INTO luck_sys_menu "
                        + "(id, menu_key, menu_name, parent_key, path, icon, sort, visible, admin_only, target) VALUES "
                        + "('system_user', 'system_user', '用户管理', 'system_console', '/system_console/users', 'icon-report-manage', 10, 1, 1, '_self'), "
                        + "('system_role', 'system_role', '角色管理', 'system_console', '/system_console/roles', 'icon-lock', 20, 1, 1, '_self'), "
                        + "('system_menu', 'system_menu', '菜单管理', 'system_console', '/system_console/menus', 'icon-settings', 30, 1, 1, '_self')");
        jdbcTemplate.update(
                "INSERT IGNORE INTO luck_sys_menu "
                        + "(id, menu_key, menu_name, parent_key, path, icon, sort, visible, admin_only, target) "
                        + "VALUES ('system_console', 'system_console', '系统管理', '', '/system_console', "
                        + "'icon-settings', 40, 1, 1, '_self')");
        jdbcTemplate.update(
                "UPDATE luck_sys_menu SET sort = 40 WHERE menu_key = 'system_console' AND sort = 100");
    }
}
