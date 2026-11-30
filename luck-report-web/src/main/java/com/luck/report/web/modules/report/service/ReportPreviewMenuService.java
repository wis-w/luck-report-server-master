package com.luck.report.web.modules.report.service;

import com.luck.report.web.modules.file.domain.entity.ReportTemplate;
import com.luck.report.web.modules.file.service.ReportTemplateService;
import com.luck.report.web.modules.system.domain.entity.SysMenu;
import com.luck.report.web.modules.system.mapper.SysMenuMapper;
import org.apache.commons.lang3.StringUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * 报表预览菜单同步服务。
 *
 * <p>以数据库报表 Provider 为统一入口，维护报表与左侧预览菜单的一一对应关系。</p>
 *
 * @author wyg
 * @since 2026-11-27
 */
@Service("bean.reportPreviewMenuService")
public class ReportPreviewMenuService {

    private static final Logger log = LoggerFactory.getLogger(ReportPreviewMenuService.class);

    public static final String MENU_KEY_PREFIX = "report_preview_";

    private static final String PARENT_KEY = "business_report_group";

    private static final int FIRST_REPORT_SORT = 10;

    private final SysMenuMapper menuMapper;
    private final ReportTemplateService reportTemplateService;

    public ReportPreviewMenuService(@Qualifier("bean.sysMenuMapper") SysMenuMapper menuMapper,
                                    @Qualifier("bean.reportTemplateService") ReportTemplateService reportTemplateService) {
        this.menuMapper = menuMapper;
        this.reportTemplateService = reportTemplateService;
    }

    /**
     * 新增或更新报表对应的预览菜单，保留原菜单 ID 和角色授权关系。
     */
    @Transactional
    public synchronized void sync(String reportPath, String reportName) {
        if (StringUtils.isBlank(reportPath)) {
            return;
        }
        String menuKey = menuKeyForReport(reportPath);
        SysMenu menu = menuMapper.selectByMenuKey(menuKey);
        boolean creating = menu == null;
        boolean parentChanged = menu != null && !PARENT_KEY.equals(menu.getParentKey());
        if (creating) {
            menu = new SysMenu();
            menu.setId(UUID.randomUUID().toString().replace("-", ""));
            menu.setMenuKey(menuKey);
        }
        // 历史预览菜单迁入业务报表时重新排序；已在新分组内的菜单保留人工调整的顺序。
        if (creating || parentChanged) {
            Long maxSort = menuMapper.selectMaxSortByParentKey(PARENT_KEY);
            menu.setSort(maxSort == null || maxSort <= 0 ? FIRST_REPORT_SORT : maxSort.intValue() + 1);
        }
        menu.setMenuName(normalizeMenuName(reportName, reportPath));
        menu.setParentKey(PARENT_KEY);
        menu.setPath(buildPreviewPath(reportPath));
        menu.setIcon("icon-preview");
        menu.setVisible(Boolean.TRUE);
        menu.setAdminOnly(Boolean.FALSE);
        menu.setTarget("_blank");
        menu.setBuiltIn(Boolean.FALSE);
        if (creating) {
            menuMapper.insert(menu);
            log.info("[LuckReport-Menu] 创建报表预览菜单: reportPath={}, menuKey={}, menuId={}",
                    reportPath, menuKey, menu.getId());
        } else {
            menuMapper.update(menu);
            log.info("[LuckReport-Menu] 更新报表预览菜单: reportPath={}, menuKey={}, menuId={}",
                    reportPath, menuKey, menu.getId());
        }
    }

    /**
     * 删除报表对应的预览菜单，并清理角色对该菜单的授权。
     */
    @Transactional
    public synchronized void delete(String reportPath) {
        if (StringUtils.isBlank(reportPath)) {
            return;
        }
        SysMenu menu = menuMapper.selectByMenuKey(menuKeyForReport(reportPath));
        if (menu != null) {
            deleteMenu(menu);
        } else {
            log.debug("[LuckReport-Menu] 报表预览菜单不存在，无需删除: reportPath={}", reportPath);
        }
    }

    /**
     * 启动时回填历史报表菜单，并清理已经不存在报表的残留菜单。
     */
    @Transactional
    public void backfill() {
        List<ReportTemplate> reports = reportTemplateService.listAll();
        Set<String> activeMenuKeys = new HashSet<String>();
        int reportCount = 0;
        int deletedCount = 0;
        if (reports != null) {
            for (ReportTemplate report : reports) {
                if (report == null || StringUtils.isBlank(report.getId())) {
                    continue;
                }
                String reportPath = "db:" + report.getId();
                sync(reportPath, report.getTitle());
                activeMenuKeys.add(menuKeyForReport(reportPath));
                reportCount++;
            }
        }
        // 仅清理动态预览菜单，内置菜单和用户自定义菜单不受影响。
        for (SysMenu menu : menuMapper.selectAll()) {
            if (menu != null && menu.getMenuKey() != null
                    && menu.getMenuKey().startsWith(MENU_KEY_PREFIX)
                    && !activeMenuKeys.contains(menu.getMenuKey())) {
                deleteMenu(menu);
                deletedCount++;
            }
        }
        log.info("[LuckReport-Menu] 报表预览菜单回填完成: reports={}, deletedStaleMenus={}",
                reportCount, deletedCount);
    }

    /**
     * 根据报表完整路径生成稳定、唯一的菜单编码。
     */
    public static String menuKeyForReport(String reportPath) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256")
                    .digest(reportPath.getBytes(StandardCharsets.UTF_8));
            StringBuilder key = new StringBuilder(MENU_KEY_PREFIX);
            // menu_key 最大 64 字符，保留 128 位哈希即可避免碰撞且满足字段长度。
            for (int i = 0; i < Math.min(digest.length, 16); i++) {
                byte value = digest[i];
                key.append(Character.forDigit((value >>> 4) & 0xF, 16));
                key.append(Character.forDigit(value & 0xF, 16));
            }
            return key.toString();
        } catch (Exception e) {
            log.error("[LuckReport-Menu] 生成报表预览菜单编码失败: reportPath={}", reportPath, e);
            throw new IllegalStateException("无法生成报表预览菜单编码", e);
        }
    }

    private void deleteMenu(SysMenu menu) {
        menuMapper.deleteRoleMenusByMenuId(menu.getId());
        menuMapper.deleteById(menu.getId());
        log.info("[LuckReport-Menu] 删除报表预览菜单及角色授权: menuId={}, menuKey={}",
                menu.getId(), menu.getMenuKey());
    }

    private String normalizeMenuName(String reportName, String reportPath) {
        String name = StringUtils.defaultIfBlank(reportName, reportPath).trim();
        return name.length() > 128 ? name.substring(0, 128) : name;
    }

    private String buildPreviewPath(String reportPath) {
        String encodedPath;
        try {
            encodedPath = URLEncoder.encode(reportPath, StandardCharsets.UTF_8.name());
        } catch (Exception e) {
            log.error("[LuckReport-Menu] 生成报表预览路径失败: reportPath={}", reportPath, e);
            throw new IllegalStateException("无法生成报表预览路径", e);
        }
        return "/preview?reportPath=" + encodedPath + "&mode=preview";
    }
}
