package com.example.ai_interview.config;

import com.example.ai_interview.admin.VisitLogInterceptor;
import com.example.ai_interview.common.AuthInterceptor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.web.servlet.config.annotation.CorsRegistry;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/**
 * Web MVC 配置：注册 JWT 拦截器 + 访问量统计拦截器 + 跨域 + 首页重定向。
 * 注意：本项目不引入 Spring Security 全量框架，仅使用 spring-security-crypto 的 BCryptPasswordEncoder 做密码哈希。
 * uploads 目录不再通过静态映射直接暴露，文件访问统一走 FileAccessController 鉴权。
 */
@Configuration
public class WebConfig implements WebMvcConfigurer {

    private final AuthInterceptor authInterceptor;
    private final VisitLogInterceptor visitLogInterceptor;

    public WebConfig(AuthInterceptor authInterceptor,
                     VisitLogInterceptor visitLogInterceptor) {
        this.authInterceptor = authInterceptor;
        this.visitLogInterceptor = visitLogInterceptor;
    }

    @Bean
    public BCryptPasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(authInterceptor)
                .addPathPatterns("/api/**")
                .excludePathPatterns(
                        "/api/auth/register",
                        "/api/auth/login",
                        "/api/smoke/**",
                        "/api/support/chat/**",
                        "/health",
                        "/actuator/**");
        // 页面访问量统计：只记录静态 HTML 页面加载
        registry.addInterceptor(visitLogInterceptor)
                .addPathPatterns("/*.html")
                .excludePathPatterns("/api/**", "/files/**");
    }

    @Override
    public void addViewControllers(org.springframework.web.servlet.config.annotation.ViewControllerRegistry registry) {
        // 首页：默认进入登录页；用户登录/选择游客后由 login.html 跳转到论坛页
        registry.addViewController("/").setViewName("redirect:/login.html");
    }

    @Override
    public void addCorsMappings(CorsRegistry registry) {
        registry.addMapping("/api/**")
                .allowedOriginPatterns("*")
                .allowedMethods("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS")
                .allowedHeaders("*")
                .allowCredentials(true)
                .maxAge(3600);
    }
}