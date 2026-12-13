package com.example.ai_interview.common;

/**
 * 统一响应体。code: 0 成功；40001 参数错误；40100 未登录；40300 无权限；50000 服务端错误；50300 模型调用失败。
 */
public class Result<T> {

    private final int code;
    private final String message;
    private final T data;

    private Result(int code, String message, T data) {
        this.code = code;
        this.message = message;
        this.data = data;
    }

    public static <T> Result<T> ok(T data) {
        return new Result<>(ErrorCodes.OK, "ok", data);
    }

    public static <T> Result<T> ok() {
        return new Result<>(ErrorCodes.OK, "ok", null);
    }

    public static <T> Result<T> error(int code, String message) {
        return new Result<>(code, message, null);
    }

    public static <T> Result<T> error(ErrorCodeHolder holder) {
        return new Result<>(holder.getCode(), holder.getMessage(), null);
    }

    public int getCode() {
        return code;
    }

    public String getMessage() {
        return message;
    }

    public T getData() {
        return data;
    }
}