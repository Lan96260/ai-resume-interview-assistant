package com.example.ai_interview.auth;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.example.ai_interview.common.BizException;
import com.example.ai_interview.common.JwtUtil;
import com.example.ai_interview.common.UserAuditCleanupService;
import com.example.ai_interview.market.MarketNoticeService;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;

/**
 * 注册 / 登录 / 当前用户查询。
 */
@Service
public class AuthService {

    private final UserMapper userMapper;
    private final JwtUtil jwtUtil;
    private final BCryptPasswordEncoder encoder;
    private final MarketNoticeService noticeService;
    private final UserAuditCleanupService auditCleanupService;
    private final LoginRateLimiter loginRateLimiter;

    public AuthService(UserMapper userMapper, JwtUtil jwtUtil, BCryptPasswordEncoder encoder,
                       MarketNoticeService noticeService, UserAuditCleanupService auditCleanupService,
                       LoginRateLimiter loginRateLimiter) {
        this.userMapper = userMapper;
        this.jwtUtil = jwtUtil;
        this.encoder = encoder;
        this.noticeService = noticeService;
        this.auditCleanupService = auditCleanupService;
        this.loginRateLimiter = loginRateLimiter;
    }

    public UserVO register(RegisterRequest req) {
        User exist = userMapper.selectOne(
                Wrappers.<User>lambdaQuery().eq(User::getEmail, req.getEmail().trim().toLowerCase()));
        if (exist != null) {
            if ("deleted".equals(exist.getStatus())) {
                // 已注销 / 被管理员删除的账号：允许再次注册为全新账号，物理删除旧账号行与其全部业务数据，旧数据不再与新账号关联
                auditCleanupService.cleanupAllByUser(exist.getId());
                userMapper.deleteById(exist.getId());
            } else {
                throw BizException.param("该邮箱已注册");
            }
        }
        // 角色解析：仅支持 user（求职者）/ company（企业），非法或空时默认求职者
        String role = req.getRole() == null ? Roles.USER : req.getRole().trim();
        if (!Roles.USER.equals(role) && !Roles.COMPANY.equals(role)) {
            throw BizException.param("角色非法，仅支持 user/company");
        }
        User user = new User();
        user.setEmail(req.getEmail().trim().toLowerCase());
        user.setPasswordHash(encoder.encode(req.getPassword()));
        user.setRole(role);
        if (Roles.COMPANY.equals(role)) {
            String companyName = req.getCompanyName() == null ? "" : req.getCompanyName().trim();
            if (companyName.isEmpty()) {
                throw BizException.param("企业名称不能为空");
            }
            user.setCompanyName(companyName);
            user.setNickname(companyName);
            user.setAvatarColor("accent");
            // 新注册企业默认未通过审核：待管理员审核企业资料（含资质证明）后才可发布岗位
            user.setAuditStatus("pending");
        } else {
            user.setNickname(req.getNickname() == null || req.getNickname().isBlank()
                    ? req.getEmail().split("@")[0] : req.getNickname().trim());
            user.setAvatarColor("primary");
        }
        user.setStatus("active");
        userMapper.insert(user);
        // 新注册用户下发默认系统欢迎消息
        try {
            noticeService.welcomeForNewUser(user.getId(), role);
        } catch (Exception ignored) {
        }
        return UserVO.from(user);
    }

    public LoginResult login(LoginRequest req) {
        return login(req, "unknown");
    }

    public LoginResult login(LoginRequest req, String clientIp) {
        String email = req.getEmail().trim().toLowerCase();
        loginRateLimiter.check(email, clientIp);
        User user = userMapper.selectOne(
                Wrappers.<User>lambdaQuery().eq(User::getEmail, email));
        if (user == null || !encoder.matches(req.getPassword(), user.getPasswordHash())) {
            loginRateLimiter.onFailure(email, clientIp);
            throw BizException.param("邮箱或密码错误");
        }
        loginRateLimiter.onSuccess(email, clientIp);
        if ("banned".equals(user.getStatus())) {
            throw BizException.forbidden("账号已被封禁，请联系管理员");
        }
        if ("deleted".equals(user.getStatus())) {
            throw BizException.param("该账号已注销，无法登录");
        }
        String token = jwtUtil.createToken(user.getId());
        return new LoginResult(token, UserVO.from(user));
    }

    public UserVO me(Long userId) {
        User user = userMapper.selectById(userId);
        if (user == null) {
            throw BizException.unauthorized("用户不存在");
        }
        if ("deleted".equals(user.getStatus()) || "banned".equals(user.getStatus())) {
            throw BizException.unauthorized("账号已被删除或封禁");
        }
        return UserVO.from(user);
    }

    /**
     * 修改密码：校验原密码后更新为新密码，用户在新密码生效后使用新密码登录。
     */
    public void changePassword(Long userId, PasswordChangeRequest req) {
        User user = userMapper.selectById(userId);
        if (user == null) {
            throw BizException.unauthorized("用户不存在");
        }
        if (!encoder.matches(req.getOldPassword(), user.getPasswordHash())) {
            throw BizException.param("原密码不正确");
        }
        if (req.getOldPassword().equals(req.getNewPassword())) {
            throw BizException.param("新密码不能与原密码相同");
        }
        user.setPasswordHash(encoder.encode(req.getNewPassword()));
        userMapper.updateById(user);
    }

    /**
     * 修改邮箱：需输入当前登录邮箱（旧邮箱）验证；新邮箱不能与其他账号重复。
     * 修改后返回新的用户视图，原 token 仍有效。
     */
    public UserVO changeEmail(Long userId, EmailChangeRequest req) {
        User user = userMapper.selectById(userId);
        if (user == null) {
            throw BizException.unauthorized("用户不存在");
        }
        String oldEmail = req.getOldEmail().trim().toLowerCase();
        if (!oldEmail.equals(user.getEmail())) {
            throw BizException.param("当前登录邮箱（旧邮箱）不正确");
        }
        String newEmail = req.getNewEmail().trim().toLowerCase();
        if (newEmail.equals(user.getEmail())) {
            throw BizException.param("新邮箱与原邮箱相同");
        }
        User exist = userMapper.selectOne(
                Wrappers.<User>lambdaQuery().eq(User::getEmail, newEmail));
        if (exist != null && !exist.getId().equals(userId)) {
            throw BizException.param("该邮箱已被其他账号使用");
        }
        user.setEmail(newEmail);
        userMapper.updateById(user);
        return UserVO.from(user);
    }

    /**
     * 注销账号：软删除（status=deleted），保留历史数据便于追溯，
     * 注销后该账号无法再登录，前端需清除本地登录态。
     */
    public void deactivate(Long userId) {
        User user = userMapper.selectById(userId);
        if (user == null) {
            throw BizException.unauthorized("用户不存在");
        }
        if ("deleted".equals(user.getStatus())) {
            throw BizException.param("该账号已注销");
        }
        user.setStatus("deleted");
        userMapper.updateById(user);
        // 注销用户：全量级联清理其全部业务数据，管理员与其他用户不再看到该用户的任何信息
        auditCleanupService.cleanupAllByUser(userId);
    }

    /**
     * 登录成功返回结构：{token, user}
     */
    public static class LoginResult {
        private final String token;
        private final UserVO user;

        public LoginResult(String token, UserVO user) {
            this.token = token;
            this.user = user;
        }

        public String getToken() {
            return token;
        }

        public UserVO getUser() {
            return user;
        }
    }
}