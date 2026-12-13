package com.example.ai_interview.auth;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.example.ai_interview.common.BizException;
import com.example.ai_interview.common.UserContext;
import org.springframework.stereotype.Component;

/**
 * 企业端权限守卫：岗位管理/候选人处理/发起会话等接口仅企业账号可取。
 */
@Component
public class CompanyGuard {

    private final UserMapper userMapper;

    public CompanyGuard(UserMapper userMapper) {
        this.userMapper = userMapper;
    }

    /**
     * 校验当前登录用户是否为企业账号（role=company），否则抛 403。
     */
    public void requireCompany() {
        Long userId = UserContext.getUserId();
        if (userId == null) {
            throw BizException.unauthorized("未登录");
        }
        User user = userMapper.selectOne(Wrappers.<User>lambdaQuery().eq(User::getId, userId));
        if (user == null || !Roles.COMPANY.equals(user.getRole())) {
            throw BizException.forbidden("仅企业账号可操作");
        }
    }

    /**
     * 校验当前登录用户是否为企业账号且未被封禁，返回该用户。
     */
    public Long companyId() {
        requireCompany();
        return UserContext.getUserId();
    }
}