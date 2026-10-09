package com.campus.stationery.auth.service;

import com.campus.stationery.auth.dto.RegisterRequest;
import com.campus.stationery.auth.dto.UserResponse;
import com.campus.stationery.auth.mapper.UserMapper;
import com.campus.stationery.auth.model.AppPrincipal;
import com.campus.stationery.common.exception.BusinessException;
import java.time.Clock;
import java.time.LocalDateTime;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.userdetails.*;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

// AI辅助：预检查提供中文错误；数据库唯一键兜底竞争插入。单行INSERT本身原子执行。
@Service
public class AccountService implements UserDetailsService {
    private final UserMapper mapper;
    private final PasswordEncoder encoder;
    private final Clock clock;
    public AccountService(UserMapper mapper, PasswordEncoder encoder, Clock clock) {
        this.mapper = mapper; this.encoder = encoder; this.clock = clock;
    }
    public UserResponse register(RegisterRequest input) {
        checkDuplicate(input);
        try { mapper.insert(input.username(), input.email(), encoder.encode(input.password()), LocalDateTime.now(clock)); }
        catch (DuplicateKeyException ex) { checkDuplicate(input); throw ex; }
        return UserResponse.from(mapper.findByUsername(input.username()));
    }
    private void checkDuplicate(RegisterRequest input) {
        if (mapper.findByUsername(input.username()) != null)
            throw new BusinessException("USERNAME_EXISTS", "用户名已被使用", HttpStatus.CONFLICT);
        if (mapper.findByEmail(input.email()) != null)
            throw new BusinessException("EMAIL_EXISTS", "邮箱已被使用", HttpStatus.CONFLICT);
    }
    @Override public UserDetails loadUserByUsername(String username) {
        var account = mapper.findByUsername(username);
        if (account == null) throw new UsernameNotFoundException("用户不存在");
        return new AppPrincipal(account);
    }
}
