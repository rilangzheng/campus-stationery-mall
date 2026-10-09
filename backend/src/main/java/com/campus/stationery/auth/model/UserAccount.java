package com.campus.stationery.auth.model;

import java.time.LocalDateTime;

// AI辅助：数据库对象仅在服务内部使用，不能直接作为HTTP响应。
public record UserAccount(Long id, String username, String email, String passwordHash,
                          String role, LocalDateTime createdAt) {}
