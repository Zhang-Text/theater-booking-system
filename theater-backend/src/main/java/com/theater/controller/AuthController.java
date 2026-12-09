package com.theater.controller;

import com.theater.common.Result;
import com.theater.dto.LoginDTO;
import com.theater.dto.RegisterDTO;
import com.theater.security.LoginUser;
import com.theater.service.AuthService;
import com.theater.vo.LoginVO;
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
}
