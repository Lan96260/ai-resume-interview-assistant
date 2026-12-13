package com.example.ai_interview.common;

import io.jsonwebtoken.JwtException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

/**
 * JWT 鉴权拦截器：校验 Authorization: Bearer {token}，通过后写入 UserContext。
 * <p>规则：写接口一律强制登录；浏览类 GET 接口采用「可选登录」——未登录放行（UserContext 为空），
 * 携带有效 token 则识别用户（用于 favorited 等字段）。M5 讨论区公开浏览即依赖此机制。</p>
 */
@Component
public class AuthInterceptor implements HandlerInterceptor {

    /** 可选登录的 GET 接口前缀：讨论区列表/详情/评论/城市、公司联想/聚合、市场岗位浏览，均允许未登录浏览 */
    private static final String[] OPTIONAL_GET_PREFIXES = {
            "/api/forum/cities",
            "/api/forum/posts",
            "/api/forum/posts/",
            "/api/companies/search",
            "/api/companies/",
            "/api/user/cities",
            "/api/market/jobs",
            "/api/market/jobs/",
            "/api/market/categories",
            "/api/market/companies/"
    };

    private final JwtUtil jwtUtil;

    public AuthInterceptor(JwtUtil jwtUtil) {
        this.jwtUtil = jwtUtil;
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        String method = request.getMethod();
        String uri = request.getRequestURI();
        boolean optionalGet = "GET".equals(method) && isOptionalPrefix(uri);
        if (optionalGet) {
            String auth = request.getHeader("Authorization");
            if (auth != null && auth.startsWith("Bearer ")) {
                try {
                    UserContext.setUserId(jwtUtil.parseUserId(auth.substring(7).trim()));
                } catch (JwtException | IllegalArgumentException e) {
                    throw BizException.unauthorized("token 无效或已过期");
                }
            }
            return true;
        }
        String auth = request.getHeader("Authorization");
        if (auth == null || !auth.startsWith("Bearer ")) {
            throw BizException.unauthorized("未登录或 token 缺失");
        }
        String token = auth.substring(7).trim();
        try {
            Long userId = jwtUtil.parseUserId(token);
            UserContext.setUserId(userId);
            return true;
        } catch (JwtException | IllegalArgumentException e) {
            throw BizException.unauthorized("token 无效或已过期");
        }
    }

    private boolean isOptionalPrefix(String uri) {
        for (String prefix : OPTIONAL_GET_PREFIXES) {
            if (uri.equals(prefix) || uri.startsWith(prefix)) {
                return true;
            }
        }
        return false;
    }

    @Override
    public void afterCompletion(HttpServletRequest request, HttpServletResponse response, Object handler, Exception ex) {
        UserContext.clear();
    }
}