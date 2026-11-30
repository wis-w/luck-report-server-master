package com.luck.report.web.security.service.impl;

import com.luck.report.infra.modules.servlet.provider.ApiRequest;
import com.luck.report.web.modules.report.service.ReportPreviewMenuService;
import com.luck.report.web.modules.role.service.ReportRoleService;
import com.luck.report.web.security.service.MenuPermissionService;
import lombok.AllArgsConstructor;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Component;

/**
 * 报表预览权限校验器。
 *
 * @author luck-report
 * @since 1.2.0
 */
@Component("bean.reportAccessChecker")
@AllArgsConstructor
public class ReportAccessChecker {

    @Qualifier("bean.reportRoleService")
    private final ReportRoleService roleDataService;

    @Qualifier("bean.menuPermissionService")
    private final MenuPermissionService menuPermissionService;

    @Qualifier("bean.reportPreviewMenuService")
    private final ReportPreviewMenuService reportPreviewMenuService;

    public boolean canPreview(ApiRequest request, String reportPath) {
        if (roleDataService.canPreview(request, reportPath)) {
            return true;
        }
        // 动态预览菜单本身也是报表预览授权，角色管理页分配后即可直接访问。
        return menuPermissionService.hasMenuKey(request,
                ReportPreviewMenuService.menuKeyForReport(reportPath));
    }
}
