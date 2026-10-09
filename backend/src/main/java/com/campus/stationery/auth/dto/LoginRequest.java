package com.campus.stationery.auth.dto;

import jakarta.validation.constraints.*;

public record LoginRequest(
        @NotBlank @Pattern(regexp="[a-z0-9_]{3,20}") String username,
        @NotNull @Pattern(regexp="[!-~]{8,64}", message="密码须为8至64位可打印ASCII字符且不能包含空格") String password) {
    public LoginRequest { username = RegisterRequest.normalize(username); }
}
