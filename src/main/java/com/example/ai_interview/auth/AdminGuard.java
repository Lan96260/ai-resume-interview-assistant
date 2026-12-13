package com.example.ai_interview.auth;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.example.ai_interview.common.BizException;
import com.example.ai_interview.common.UserContext;
import org.springframework.stereotype.Component;

/**
 * 管理员权限守卫：统计类接口（AI 成本看板 / 语音延迟看板）属运营数据，仅管理员可见。
 */
@Component
public class AdminGuard {

    public static final String USER_ROLE_KEY = "role";

    private final UserMapper userMapper;

    public AdminGuard(UserMapper userMapper) {
        this.userMapper = userMapper;
    }

    /**
     * 校验当前登录用户是否为管理员，否则抛 403。
     */
    public void requireAdmin() {
        Long userId = UserContext.getUserId();
        if (userId == null) {
            throw BizException.unauthorized("未登录");
        }
        User user = userMapper.selectOne(Wrappers.<User>lambdaQuery().eq(User::getId, userId));
        if (user == null || !Roles.ADMIN.equals(user.getRole())) {
            throw BizException.forbidden("仅管理员可查看");
        }
    }
}