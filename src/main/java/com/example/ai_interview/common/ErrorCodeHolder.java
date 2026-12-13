package com.example.ai_interview.common;

/**
 * 错误码携带接口，供 Result 与 BizException 复用。
 */
public interface ErrorCodeHolder {

    int getCode();

    String getMessage();
}