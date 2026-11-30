package com.luck.report.web.modules.system.controller;

import com.luck.report.web.annotation.Anonymous;
import com.luck.report.web.common.domain.vo.ResultVO;
import com.luck.report.web.modules.system.domain.dto.LoginDTO;
import com.luck.report.web.modules.system.domain.dto.UserPasswordDTO;
import com.luck.report.web.modules.system.domain.dto.UserProfileDTO;
import com.luck.report.web.modules.system.domain.vo.CurrentUserVO;
import com.luck.report.web.modules.system.domain.vo.LoginVO;
import com.luck.report.web.modules.system.service.AuthService;
import com.luck.report.web.utils.ResultVOUtils;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 登录认证接口。
 *
 * @author wyg
 * @since 2026-11-27
 */
@RestController("bean.systemAuthController")
@RequestMapping("${luck-report.servletPrefix:}/system/auth")
public class SystemAuthController {

    private final AuthService authService;

    public SystemAuthController(@Qualifier("bean.systemAuthService") AuthService authService) {
        this.authService = authService;
    }

    @Anonymous
    @PostMapping("/login")
    public ResultVO<LoginVO> login(@RequestBody LoginDTO dto) {
        return ResultVOUtils.success("success.system.login", authService.login(dto));
    }

    @GetMapping("/me")
    public ResultVO<CurrentUserVO> me() {
        return ResultVOUtils.success("success.system.me", authService.currentUser());
    }

    @PutMapping("/profile")
    public ResultVO<CurrentUserVO> updateProfile(@RequestBody UserProfileDTO dto) {
        return ResultVOUtils.success("success.system.profileUpdated", authService.updateProfile(dto));
    }

    @PutMapping("/password")
    public ResultVO<Boolean> changePassword(@RequestBody UserPasswordDTO dto) {
        authService.changePassword(dto);
        return ResultVOUtils.success("success.system.passwordChanged", true);
    }

    @PostMapping("/logout")
    public ResultVO<Boolean> logout() {
        authService.logout();
        return ResultVOUtils.success("success.system.logout", true);
    }
}