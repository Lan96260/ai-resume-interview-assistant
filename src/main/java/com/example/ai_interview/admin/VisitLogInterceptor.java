package com.example.ai_interview.admin;

import com.example.ai_interview.common.UserContext;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

import java.time.LocalDateTime;

/** 记录页面访问，供管理员面板统计访问量。 */
@Component
public class VisitLogInterceptor implements HandlerInterceptor {

    private final SiteVisitLogMapper siteVisitLogMapper;

    public VisitLogInterceptor(SiteVisitLogMapper siteVisitLogMapper) {
        this.siteVisitLogMapper = siteVisitLogMapper;
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        try {
            SiteVisitLog log = new SiteVisitLog();
            log.setUri(request.getRequestURI());
            log.setIp(clientIp(request));
            Long userId = UserContext.getUserId();
            log.setUserId(userId);
            log.setCreatedAt(LocalDateTime.now());
            siteVisitLogMapper.insert(log);
        } catch (Exception ignored) {
            // 访问统计失败不影响页面加载
        }
        return true;
    }

    private String clientIp(HttpServletRequest request) {
        String ip = request.getHeader("X-Forwarded-For");
        if (ip == null || ip.isBlank()) {
            ip = request.getRemoteAddr();
        } else {
            ip = ip.split(",")[0].trim();
        }
        return ip;
    }
}