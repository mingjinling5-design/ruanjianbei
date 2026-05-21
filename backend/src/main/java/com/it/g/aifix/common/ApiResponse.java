package com.it.g.aifix.common;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 统一 REST 响应体。
 *
 * @param code 业务状态码
 * @param message 响应提示语
 * @param data 响应数据
 * @param <T> 业务数据类型
 */
@Schema(name = "ApiResponse", description = "后端统一响应结构")
public record ApiResponse<T>(
        @Schema(description = "业务状态码", example = "200")
        Integer code,
        @Schema(description = "响应提示信息", example = "成功")
        String message,
        @Schema(description = "业务数据，失败时通常为 null")
        T data
) {

    public static <T> ApiResponse<T> success(T data) {
        return success(ApiErrorCode.SUCCESS.getDefaultMessage(), data);
    }

    public static <T> ApiResponse<T> success(String message, T data) {
        return new ApiResponse<>(ApiErrorCode.SUCCESS.getCode(), message, data);
    }

    public static ApiResponse<Void> success() {
        return new ApiResponse<>(ApiErrorCode.SUCCESS.getCode(), ApiErrorCode.SUCCESS.getDefaultMessage(), null);
    }

    public static <T> ApiResponse<T> error(Integer code, String message) {
        return new ApiResponse<>(code, message, null);
    }

    public static <T> ApiResponse<T> error(ApiErrorCode errorCode, String message) {
        return error(errorCode.getCode(), message);
    }

    public static <T> ApiResponse<T> error(ApiErrorCode errorCode) {
        return error(errorCode.getCode(), errorCode.getDefaultMessage());
    }
}
