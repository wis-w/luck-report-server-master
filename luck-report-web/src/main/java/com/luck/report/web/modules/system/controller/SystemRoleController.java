package com.luck.report.web.modules.system.controller;

import com.luck.report.web.common.domain.vo.ResultVO;
import com.luck.report.web.modules.system.domain.dto.RoleSaveDTO;
import com.luck.report.web.modules.system.domain.entity.SysRole;
import com.luck.report.web.modules.system.service.SysRoleService;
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
 * 系统角色管理接口。
 *
 * @author wyg
 * @since 2026-11-27
 */
@RestController("bean.systemRoleController")
@RequestMapping("${luck-report.servletPrefix:}/system/role")
public class SystemRoleController {

    private final SysRoleService roleService;

    public SystemRoleController(@Qualifier("bean.sysRoleService") SysRoleService roleService) {
        this.roleService = roleService;
    }

    @GetMapping("/list")
    public ResultVO<List<SysRole>> list() {
        return ResultVOUtils.success("success.system.roleList", roleService.listAll());
    }

    @PostMapping("/save")
    public ResultVO<SysRole> save(@RequestBody RoleSaveDTO dto) {
        return ResultVOUtils.success("success.system.roleSaved", roleService.save(dto));
    }

    @DeleteMapping("/{id}")
    public ResultVO<Boolean> delete(@PathVariable("id") String id) {
        roleService.delete(id);
        return ResultVOUtils.success("success.system.roleDeleted", true);
    }
}