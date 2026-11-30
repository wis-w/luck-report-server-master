package com.luck.report.web.modules.report.service.impl;

import com.luck.report.core.definition.ReportDefinition;
import com.luck.report.core.definition.ReportDefinitionWrapper;
import com.luck.report.core.export.ReportRender;
import com.luck.report.web.cache.ReportScopedCache;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Service;

/**
 * 报表定义服务，优先从预览缓存获取报表定义，缓存不可用时回退到已保存报表。
 *
 * @author luckyPools
 * @since 2026年05月23日
 */
@Service("bean.reportDefinitionService")
public class ReportDefinitionService {

    private static final Logger logger = LoggerFactory.getLogger(ReportDefinitionService.class);

    @Autowired
    @Qualifier("bean.reportRender")
    private ReportRender reportRender;

    /**
     * 获取报表定义并重建父子引用关系。
     *
     * @param reportPath 报表文件名，作为缓存键，不能为空
     * @return 报表定义对象，已重建父子引用关系
     */
    public ReportDefinition getReportDefinition(String reportPath) {
        Object obj = ReportScopedCache.getObject(reportPath);
        ReportDefinitionWrapper wrapper;
        if (obj instanceof ReportDefinitionWrapper) {
            wrapper = (ReportDefinitionWrapper) obj;
        } else {
            // Redis 不可用时预览缓存会写入失败，回退已保存版本，避免把缓存故障误报为数据过期。
            logger.warn("Preview report definition cache miss, fallback to persisted report: {}", reportPath);
            return reportRender.getReportDefinition(reportPath);
        }
        ReportDefinition reportDefinition = wrapper.getReportDefinition();
        if (wrapper.notBuilt()) {
            reportRender.rebuildReportDefinition(reportDefinition);
            wrapper.markBuilt();
        }
        return wrapper.getReportDefinition();
    }
}
