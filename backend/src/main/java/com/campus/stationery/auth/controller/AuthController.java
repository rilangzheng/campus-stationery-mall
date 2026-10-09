package com.campus.stationery.auth.controller;

import com.campus.stationery.auth.dto.*;
import com.campus.stationery.auth.model.AppPrincipal;
import com.campus.stationery.auth.service.AccountService;
import com.campus.stationery.common.exception.BusinessException;
import jakarta.servlet.http.*;
import jakarta.validation.Valid;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.*;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.authentication.logout.SecurityContextLogoutHandler;
import org.springframework.security.web.authentication.session.SessionAuthenticationStrategy;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.security.web.csrf.*;
import org.springframework.web.bind.annotation.*;

// AI辅助：认证身份写入Session；请求密码不返回、不记录日志。
@RestController @RequestMapping("/api/auth")
public class AuthController {
    private final AccountService accounts;
    private final AuthenticationManager authentication;
    private final SessionAuthenticationStrategy sessionStrategy;
    private final HttpSessionSecurityContextRepository contexts;
    private final HttpSessionCsrfTokenRepository csrfRepository;
    public AuthController(AccountService accounts, AuthenticationManager authentication,
                          SessionAuthenticationStrategy sessionStrategy,
                          HttpSessionSecurityContextRepository contexts, HttpSessionCsrfTokenRepository csrfRepository) {
        this.accounts = accounts; this.authentication = authentication; this.sessionStrategy = sessionStrategy;
        this.contexts = contexts; this.csrfRepository = csrfRepository;
    }
    @GetMapping("/csrf") public Map<String,String> csrf(CsrfToken token, HttpServletResponse response) {
        response.setHeader("Cache-Control", "no-store");
        return Map.of("token", token.getToken(), "headerName", token.getHeaderName());
    }
    @PostMapping("/register") @ResponseStatus(HttpStatus.CREATED)
    public UserResponse register(@Valid @RequestBody RegisterRequest input, Authentication current) {
        requireGuest(current); return accounts.register(input);
    }
    @PostMapping("/login")
    public UserResponse login(@Valid @RequestBody LoginRequest input, Authentication current,
                              HttpServletRequest request, HttpServletResponse response) {
        requireGuest(current);
        Authentication result;
        try { result = authentication.authenticate(UsernamePasswordAuthenticationToken.unauthenticated(input.username(), input.password())); }
        catch (BadCredentialsException ex) { throw new BusinessException("INVALID_CREDENTIALS", "用户名或密码错误", HttpStatus.UNAUTHORIZED); }
        sessionStrategy.onAuthentication(result, request, response);
        var context = SecurityContextHolder.createEmptyContext();
        context.setAuthentication(result); SecurityContextHolder.setContext(context);
        contexts.saveContext(context, request, response);
        return UserResponse.from((AppPrincipal)result.getPrincipal());
    }
    @GetMapping("/me") public UserResponse me(@AuthenticationPrincipal AppPrincipal user) { return UserResponse.from(user); }
    public record EmptyRequest() {}
    @PostMapping("/logout") @ResponseStatus(HttpStatus.NO_CONTENT)
    public void logout(@RequestBody EmptyRequest input, Authentication current,
                       HttpServletRequest request, HttpServletResponse response) {
        new CsrfLogoutHandler(csrfRepository).logout(request,response,current);
        var logout = new SecurityContextLogoutHandler();
        logout.setSecurityContextRepository(contexts);
        logout.logout(request,response,current);
        var cookie = new Cookie("JSESSIONID", ""); cookie.setPath("/"); cookie.setMaxAge(0);
        cookie.setHttpOnly(true); cookie.setSecure(request.isSecure()); response.addCookie(cookie);
    }
    private static void requireGuest(Authentication current) {
        if (current != null && current.isAuthenticated())
            throw new BusinessException("ALREADY_AUTHENTICATED", "当前已登录，请先退出", HttpStatus.CONFLICT);
    }
}
