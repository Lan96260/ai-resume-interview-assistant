package com.example.ai_interview.config;

import com.example.ai_interview.admin.VisitLogInterceptor;
import com.example.ai_interview.common.AuthInterceptor;
import org.springframework.beans.factory.annotation.Value;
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

    /** 允许跨域的前端来源（默认仅本机开发端口，可用 CORS_ALLOWED_ORIGIN_PATTERNS 覆盖）。 */
    @Value("${app.cors.allowed-origin-patterns:http://localhost:*,http://127.0.0.1:*}")
    private String[] allowedOriginPatterns;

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
        // 页面访问量统计：SPA 前端首页请求 "/" 会 forward 到 /index.html，
        // 需同时匹配两个入口路径，否则 site_visit 永远没有记录（在线连接数恒为 0）
        registry.addInterceptor(visitLogInterceptor)
                .addPathPatterns("/", "/index.html", "/*.html")
                .excludePathPatterns("/api/**", "/files/**");
    }

    @Override
    public void addViewControllers(org.springframework.web.servlet.config.annotation.ViewControllerRegistry registry) {
        // 首页：切入新版 Vue 前端（index.html），登录由 Vue 路由接管
        registry.addViewController("/").setViewName("forward:/index.html");
    }

    @Override
    public void addCorsMappings(CorsRegistry registry) {
        registry.addMapping("/api/**")
                .allowedOriginPatterns(allowedOriginPatterns)
                .allowedMethods("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS")
                .allowedHeaders("*")
                .allowCredentials(false)
                .maxAge(3600);
    }
}