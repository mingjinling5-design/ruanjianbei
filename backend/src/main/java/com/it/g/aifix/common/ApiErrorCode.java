package com.it.g.aifix.common;

/**
 * 统一业务错误码定义。
 */
public enum ApiErrorCode {

    SUCCESS(200, "成功"),
    BAD_REQUEST(400, "请求参数错误"),
    UNAUTHORIZED(401, "未登录或登录态已失效"),
    FORBIDDEN(403, "权限不足"),
    NOT_FOUND(404, "接口或资源不存在"),
    NOT_IMPLEMENTED(501, "功能暂未开放"),
    INTERNAL_SERVER_ERROR(500, "系统繁忙，请稍后重试");

    private final int code;
    private final String defaultMessage;

    ApiErrorCode(int code, String defaultMessage) {
        this.code = code;
        this.defaultMessage = defaultMessage;
    }

    public int getCode() {
        return code;
    }

    public String getDefaultMessage() {
        return defaultMessage;
    }
}
