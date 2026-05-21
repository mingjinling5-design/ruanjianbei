package com.it.g.aifix.common;

/**
 * 业务异常，统一交由全局异常处理器转换为标准 JSON 响应。
 */
public class BusinessException extends RuntimeException {

    private final ApiErrorCode errorCode;
    private final Integer code;

    public BusinessException(String message) {
        this(ApiErrorCode.BAD_REQUEST, message);
    }

    public BusinessException(ApiErrorCode errorCode) {
        this(errorCode, errorCode.getDefaultMessage());
    }

    public BusinessException(ApiErrorCode errorCode, String message) {
        super(message);
        this.errorCode = errorCode;
        this.code = errorCode.getCode();
    }

    public BusinessException(Integer code, String message) {
        super(message);
        this.errorCode = null;
        this.code = code;
    }

    public Integer getCode() {
        return code;
    }

    public ApiErrorCode getErrorCode() {
        return errorCode;
    }

    public static BusinessException badRequest(String message) {
        return new BusinessException(ApiErrorCode.BAD_REQUEST, message);
    }

    public static BusinessException unauthorized(String message) {
        return new BusinessException(ApiErrorCode.UNAUTHORIZED, message);
    }

    public static BusinessException forbidden(String message) {
        return new BusinessException(ApiErrorCode.FORBIDDEN, message);
    }

    public static BusinessException internalError(String message) {
        return new BusinessException(ApiErrorCode.INTERNAL_SERVER_ERROR, message);
    }
}
