package com.example.ai_interview.common;

/**
 * 业务错误码（与《开发交接说明书》5.1 统一响应约定一致）。
 */
public final class ErrorCodes {

    private ErrorCodes() {
    }

    /** 成功 */
    public static final int OK = 0;
    /** 参数错误 */
    public static final int PARAM_ERROR = 40001;
    /** 未登录 */
    public static final int UNAUTHORIZED = 40100;
    /** 无权限 */
    public static final int FORBIDDEN = 40300;
    /** 资源不存在 */
    public static final int NOT_FOUND = 40400;
    /** 服务端错误 */
    public static final int SERVER_ERROR = 50000;
    /** 请求过于频繁 */
    public static final int RATE_LIMITED = 42900;
    /** 模型调用失败 */
    public static final int MODEL_ERROR = 50300;
}