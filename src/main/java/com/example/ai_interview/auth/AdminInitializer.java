package com.example.ai_interview.auth;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Component;

/**
 * 启动时预置管理员账号（app.admin.*）：邮箱不存在时自动创建，role=admin。
 * <p>账号密码仅后端持有并在环境变量配置，普通用户前端无任何入口可见。
 * 默认账号：admin@aimate.com / Admin@2025</p>
 */
@Component
public class AdminInitializer implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(AdminInitializer.class);

    private final UserMapper userMapper;
    private final BCryptPasswordEncoder encoder;
    private final String adminEmail;
    private final String adminPassword;
    private final String adminNickname;

    private final com.example.ai_interview.market.MarketNoticeService noticeService;

    public AdminInitializer(UserMapper userMapper,
                            BCryptPasswordEncoder encoder,
                            com.example.ai_interview.market.MarketNoticeService noticeService,
                            @Value("${app.admin.email}") String adminEmail,
                            @Value("${app.admin.password}") String adminPassword,
                            @Value("${app.admin.nickname}") String adminNickname) {
        this.userMapper = userMapper;
        this.encoder = encoder;
        this.noticeService = noticeService;
        this.adminEmail = adminEmail.trim().toLowerCase();
        this.adminPassword = adminPassword;
        this.adminNickname = adminNickname;
    }

    @Override
    public void run(ApplicationArguments args) {
        try {
            User exist = userMapper.selectOne(
                    Wrappers.<User>lambdaQuery().eq(User::getEmail, adminEmail));
            if (exist != null) {
                log.info("预置管理员已存在：{}", adminEmail);
            } else {
                User admin = new User();
                admin.setEmail(adminEmail);
                admin.setPasswordHash(encoder.encode(adminPassword));
                admin.setNickname(adminNickname);
                admin.setRole(Roles.ADMIN);
                userMapper.insert(admin);
                log.info("预置管理员创建成功：{}", adminEmail);
            }
        } catch (Exception e) {
            log.warn("预置管理员初始化失败（不影响启动）：{}", e.getMessage());
        }
        // 对存量用户一次性下发欢迎广播（仅执行一次，防重复）
        try {
            noticeService.broadcastWelcomeOnce();
        } catch (Exception e) {
            log.warn("存量用户欢迎广播失败（不影响启动）：{}", e.getMessage());
        }
    }
}