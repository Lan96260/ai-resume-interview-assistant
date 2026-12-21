package com.example.ai_interview.common;

/**
 * 携带错误码的业务异常，由全局异常处理器统一转成 Result。
 */
public class BizException extends RuntimeException implements ErrorCodeHolder {

    private final int code;

    public BizException(int code, String message) {
        super(message);
        this.code = code;
    }

    public static BizException param(String message) {
        return new BizException(ErrorCodes.PARAM_ERROR, message);
    }

    public static BizException unauthorized(String message) {
        return new BizException(ErrorCodes.UNAUTHORIZED, message);
    }

    public static BizException forbidden(String message) {
        return new BizException(ErrorCodes.FORBIDDEN, message);
    }

    public static BizException server(String message) {
        return new BizException(ErrorCodes.SERVER_ERROR, message);
    }

    public static BizException model(String message) {
        return new BizException(ErrorCodes.MODEL_ERROR, message);
    }

    public static BizException tooMany(String message) {
        return new BizException(ErrorCodes.RATE_LIMITED, message);
    }

    @Override
    public int getCode() {
        return code;
    }
}