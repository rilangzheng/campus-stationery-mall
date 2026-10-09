package com.campus.stationery.auth.dto;

import jakarta.validation.constraints.*;
import java.util.Locale;

// AI辅助：只归一化账号字段，密码不裁剪。
public record RegisterRequest(
        @NotBlank @Pattern(regexp="[a-z0-9_]{3,20}", message="用户名须为3至20位字母、数字或下划线") String username,
        @NotBlank @Email @Size(max=254) @Pattern(regexp="[\\x21-\\x7E]+", message="邮箱须为ASCII字符") String email,
        @NotNull @Pattern(regexp="[!-~]{8,64}", message="密码须为8至64位可打印ASCII字符且不能包含空格") String password) {
    public RegisterRequest {
        username = normalize(username); email = normalize(email);
    }
    static String normalize(String value) { return value == null ? null : value.strip().toLowerCase(Locale.ROOT); }
}
