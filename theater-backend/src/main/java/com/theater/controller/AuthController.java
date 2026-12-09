package com.theater.controller;

import io.swagger.v3.oas.annotations.tags.Tag;
import com.theater.common.Result;
import com.theater.dto.LoginDTO;
import com.theater.dto.PasswordUpdateDTO;
import com.theater.dto.ProfileUpdateDTO;
import com.theater.dto.RegisterDTO;
import com.theater.security.LoginUser;
import com.theater.service.AuthService;
import com.theater.vo.LoginVO;
import com.theater.vo.ProfileVO;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import javax.validation.Valid;

/**
 * 认证接口
 */
@RestController
@RequestMapping("/auth")
@RequiredArgsConstructor
@Validated
@Tag(name = "认证与个人中心", description = "登录、注册；个人资料、修改密码、头像")
public class AuthController {

    private final AuthService authService;

    /** 登录 */
    @PostMapping("/login")
    public Result<LoginVO> login(@RequestBody @Valid LoginDTO dto) {
        return Result.success("登录成功", authService.login(dto));
    }

    /** 注册（仅普通用户） */
    @PostMapping("/register")
    public Result<Void> register(@RequestBody @Valid RegisterDTO dto) {
        authService.register(dto);
        return Result.success("注册成功，请登录", null);
    }

    /** 获取当前登录用户信息（前端刷新页面后恢复状态用） */
    @GetMapping("/info")
    public Result<LoginVO> info() {
        return Result.success(authService.currentUser(LoginUser.currentUserId()));
    }

    /**
     * 退出登录
     * JWT 是无状态的，服务端没有会话可销毁，前端删掉本地 token 即可。
     * 这里保留接口是为了前端调用方便，也便于将来接入 Redis 黑名单做主动踢出。
     */
    @PostMapping("/logout")
    public Result<Void> logout() {
        return Result.success("已退出登录", null);
    }

    // ==================== 个人中心 ====================

    /**
     * 个人中心信息
     * 用户ID 从 JWT 取，路径里没有 userId —— 前端没有机会查别人的资料。
     */
    @GetMapping("/profile")
    public Result<ProfileVO> profile() {
        return Result.success(authService.profile(LoginUser.currentUserId()));
    }

    /** 修改个人资料（昵称 / 手机 / 邮箱 / 头像） */
    @PutMapping("/profile")
    public Result<ProfileVO> updateProfile(@RequestBody @Valid ProfileUpdateDTO dto) {
        return Result.success("资料已更新", authService.updateProfile(LoginUser.currentUserId(), dto));
    }

    /** 修改密码，成功后前端应清掉本地 token 重新登录 */
    @PutMapping("/password")
    public Result<Void> changePassword(@RequestBody @Valid PasswordUpdateDTO dto) {
        authService.changePassword(LoginUser.currentUserId(), dto);
        return Result.success("密码修改成功，请重新登录", null);
    }
}
