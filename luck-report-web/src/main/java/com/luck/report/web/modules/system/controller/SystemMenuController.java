package com.luck.report.web.modules.system.controller;

import com.luck.report.web.common.domain.vo.ResultVO;
import com.luck.report.web.modules.system.domain.dto.MenuSaveDTO;
import com.luck.report.web.modules.system.domain.entity.SysMenu;
import com.luck.report.web.modules.system.service.SysMenuService;
import com.luck.report.web.utils.ResultVOUtils;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 系统菜单查询接口。
 *
 * @author wyg
 * @since 2026-11-27
 */
@RestController("bean.systemMenuController")
@RequestMapping("${luck-report.servletPrefix:}/system/menu")
public class SystemMenuController {

    private final SysMenuService menuService;

    public SystemMenuController(@Qualifier("bean.sysMenuService") SysMenuService menuService) {
        this.menuService = menuService;
    }

    @GetMapping("/list")
    public ResultVO<List<SysMenu>> list() {
        return ResultVOUtils.success("success.system.menuList", menuService.listAll());
    }

    @PostMapping("/save")
    public ResultVO<SysMenu> save(@RequestBody MenuSaveDTO dto) {
        return ResultVOUtils.success("success.system.menuSaved", menuService.save(dto));
    }

    @DeleteMapping("/{id}")
    public ResultVO<Boolean> delete(@PathVariable("id") String id) {
        menuService.delete(id);
        return ResultVOUtils.success("success.system.menuDeleted", true);
    }
}