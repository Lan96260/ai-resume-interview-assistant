package com.example.ai_interview.config;

import com.example.ai_interview.admin.VisitLogInterceptor;
import com.example.ai_interview.common.AuthInterceptor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.web.servlet.config.annotation.CorsRegistry;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/**
 * Web MVC 配置：注册 JWT 拦截器 + 访问量统计拦截器 + 跨域 + 静态资源映射。
 * 注意：本项目不引入 Spring Security 全量框架，仅使用 spring-security-crypto 的 BCryptPasswordEncoder 做密码哈希。
 */
@Configuration
public class WebConfig implements WebMvcConfigurer {

    private final AuthInterceptor authInterceptor;
    private final VisitLogInterceptor visitLogInterceptor;
    private final String uploadDir;

    public WebConfig(AuthInterceptor authInterceptor,
                     VisitLogInterceptor visitLogInterceptor,
                     @Value("${app.upload.dir:./uploads}") String uploadDir) {
        this.authInterceptor = authInterceptor;
        this.visitLogInterceptor = visitLogInterceptor;
        this.uploadDir = uploadDir;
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
        // 首页：static 目录无 index.html，将 "/" 重定向到论坛页，避免 NoResourceFoundException
        registry.addViewController("/").setViewName("redirect:/forum.html");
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

    @Override
    public void addResourceHandlers(ResourceHandlerRegistry registry) {
        // 音频静态资源：/files/** -> {uploadDir}/ 根目录（AudioStorageService 保存于 {uploadDir}/audio/...）
        String base = new java.io.File(uploadDir).getAbsolutePath()
                .replace("\\", "/");
        if (!base.endsWith("/")) {
            base += "/";
        }
        registry.addResourceHandler("/files/**")
                .addResourceLocations("file:" + base);
    }
}