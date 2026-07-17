package com.it.g.aifix.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record RegisterRequest(
        @NotBlank(message = "请输入登录账号")
        @Size(min = 3, max = 64, message = "登录账号长度需在 3 到 64 个字符之间")
        @Pattern(regexp = "^[A-Za-z0-9_@.-]+$", message = "登录账号只能包含字母、数字、下划线、点、横线或 @")
        String username,

        @NotBlank(message = "请输入登录密码")
        @Size(min = 6, max = 64, message = "登录密码长度需在 6 到 64 个字符之间")
        String password,

        @Size(max = 100, message = "姓名不能超过 100 个字符")
        String realName,

        @Pattern(regexp = "^$|^1[3-9]\\d{9}$", message = "请输入有效的 11 位手机号")
        String phone,

        @Pattern(regexp = "^$|^[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$", message = "请输入有效的邮箱地址")
        String email,

        @Size(max = 120, message = "班组/部门不能超过 120 个字符")
        String groupName,

        Long teamId,

        String roleCode
) {
    public RegisterRequest(String username, String password, String realName, String phone, String email) {
        this(username, password, realName, phone, email, null, null, null);
    }

    public RegisterRequest(String username, String password, String realName, String phone, String email,
                           String groupName, String roleCode) {
        this(username, password, realName, phone, email, groupName, null, roleCode);
    }
}
