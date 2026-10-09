package com.campus.stationery.auth.dto;

import com.campus.stationery.auth.model.UserAccount;
import com.campus.stationery.auth.model.AppPrincipal;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;

// AI辅助：白名单响应字段，不返回密码和哈希。
public record UserResponse(String id, String username, String email, String role, OffsetDateTime createdAt) {
    public static UserResponse from(UserAccount u) {
        return new UserResponse(u.id().toString(), u.username(), u.email(), u.role(), u.createdAt().atOffset(ZoneOffset.ofHours(8)));
    }
    public static UserResponse from(AppPrincipal u) {
        return new UserResponse(u.id().toString(), u.getUsername(), u.email(), u.role(), u.createdAt().atOffset(ZoneOffset.ofHours(8)));
    }
}
