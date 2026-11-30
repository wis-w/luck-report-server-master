package com.luck.report.web.modules.system.controller;

import com.luck.report.web.common.domain.vo.ResultVO;
import com.luck.report.web.modules.system.domain.dto.PasswordResetDTO;
import com.luck.report.web.modules.system.domain.dto.UserSaveDTO;
import com.luck.report.web.modules.system.domain.entity.SysUser;
import com.luck.report.web.modules.system.service.SysUserService;
import com.luck.report.web.utils.ResultVOUtils;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 系统用户管理接口。
 *
 * @author wyg
 * @since 2026-11-27
 */
@RestController("bean.systemUserController")
@RequestMapping("${luck-report.servletPrefix:}/system/user")
public class SystemUserController {

    private final SysUserService userService;

    public SystemUserController(@Qualifier("bean.sysUserService") SysUserService userService) {
        this.userService = userService;
    }

    @GetMapping("/list")
    public ResultVO<List<SysUser>> list() {
        return ResultVOUtils.success("success.system.userList", userService.listAll());
    }

    @PostMapping("/save")
    public ResultVO<SysUser> save(@RequestBody UserSaveDTO dto) {
        return ResultVOUtils.success("success.system.userSaved", userService.save(dto));
    }

    @PutMapping("/password")
    public ResultVO<Boolean> resetPassword(@RequestBody PasswordResetDTO dto) {
        userService.resetPassword(dto);
        return ResultVOUtils.success("success.system.passwordReset", true);
    }

    @DeleteMapping("/{id}")
    public ResultVO<Boolean> delete(@PathVariable("id") String id) {
        userService.delete(id);
        return ResultVOUtils.success("success.system.userDeleted", true);
    }
}