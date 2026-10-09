package com.campus.stationery.auth.model;

import java.time.LocalDateTime;
import java.util.List;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.User;

// AI辅助：继承Spring User的凭据擦除逻辑；会话保留身份和角色，不保留登录明文。
public class AppPrincipal extends User {
    private final Long id;
    private final String email;
    private final String role;
    private final LocalDateTime createdAt;
    public AppPrincipal(UserAccount account) {
        super(account.username(), account.passwordHash(), List.of(new SimpleGrantedAuthority("ROLE_" + account.role())));
        id = account.id(); email = account.email(); role = account.role(); createdAt = account.createdAt();
    }
    public Long id() { return id; }
    public String email() { return email; }
    public String role() { return role; }
    public LocalDateTime createdAt() { return createdAt; }
}
