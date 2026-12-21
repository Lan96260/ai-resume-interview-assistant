package com.example.ai_interview.auth;

import com.example.ai_interview.common.RequestUtils;
import jakarta.servlet.http.HttpServletRequest;

import com.example.ai_interview.common.Result;
import com.example.ai_interview.common.UserContext;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import jakarta.validation.Valid;

/**
 * 认证接口。
 */
@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final AuthService authService;

    public AuthController(AuthService authService) {
        this.authService = authService;
    }

    @PostMapping("/register")
    public Result<UserVO> register(@Valid @RequestBody RegisterRequest req) {
        return Result.ok(authService.register(req));
    }

    @PostMapping("/login")
    public Result<AuthService.LoginResult> login(@Valid @RequestBody LoginRequest req, HttpServletRequest request) {
        return Result.ok(authService.login(req, RequestUtils.clientIp(request)));
    }

    @GetMapping("/me")
    public Result<UserVO> me() {
        return Result.ok(authService.me(UserContext.getUserId()));
    }

    /** 修改密码：校验原密码，更新为新密码。 */
    @PostMapping("/password")
    public Result<Void> changePassword(@Valid @RequestBody PasswordChangeRequest req) {
        authService.changePassword(UserContext.getUserId(), req);
        return Result.ok();
    }

    /** 修改邮箱：校验当前密码，防止账号被他人篡改。 */
    @PostMapping("/email")
    public Result<UserVO> changeEmail(@Valid @RequestBody EmailChangeRequest req) {
        return Result.ok(authService.changeEmail(UserContext.getUserId(), req));
    }

    /** 注销账号：软删除当前登录账号，注销后无法再登录 */
    @PostMapping("/deactivate")
    public Result<Void> deactivate() {
        authService.deactivate(UserContext.getUserId());
        return Result.ok();
    }
}