package com.campus.stationery.auth;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.annotation.Transactional;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

// AI辅助：真实MySQL与实际CSRF token测试；每个测试事务回滚，不创建正式账号。
@SpringBootTest @AutoConfigureMockMvc @ActiveProfiles("test") @Transactional
class AuthIntegrationTest {
    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;
    @Autowired JdbcTemplate jdbc;
    @Autowired PasswordEncoder encoder;
    static final String ACCOUNT = "{\"username\":\"  AuthStudent  \",\"email\":\" AUTHSTUDENT@example.com \",\"password\":\"TestPass123!\"}";
    record Client(MockHttpSession session, String token) {}
    Client client(MockHttpSession session) throws Exception {
        var request = get("/api/auth/csrf");
        if (session != null) request.session(session);
        var result = mvc.perform(request).andExpect(status().isOk())
                .andExpect(jsonPath("$.headerName").value("X-CSRF-TOKEN")).andReturn();
        return new Client((MockHttpSession)result.getRequest().getSession(false), json.readTree(result.getResponse().getContentAsString()).get("token").asText());
    }
    MvcResult postJson(String path, String body, Client client, int status) throws Exception {
        return mvc.perform(post(path).session(client.session()).header("X-CSRF-TOKEN", client.token())
                .contentType("application/json").content(body)).andExpect(status().is(status)).andReturn();
    }
    void register(Client client) throws Exception { postJson("/api/auth/register", ACCOUNT, client, 201); }
    Client login(Client client) throws Exception {
        postJson("/api/auth/login", "{\"username\":\" AUTHSTUDENT \",\"password\":\"TestPass123!\"}", client, 200);
        return client(client.session());
    }
    @Test void registrationNormalizesHashesAndDoesNotLogin() throws Exception {
        var c = client(null); var result = postJson("/api/auth/register", ACCOUNT, c, 201);
        var body = json.readTree(result.getResponse().getContentAsString());
        assertTrue(body.get("id").isTextual()); assertEquals("authstudent",body.get("username").asText());
        assertEquals("authstudent@example.com",body.get("email").asText()); assertEquals("CUSTOMER",body.get("role").asText());
        assertNull(body.get("passwordHash")); assertNull(body.get("password"));
        String hash = jdbc.queryForObject("SELECT password_hash FROM app_user WHERE username='authstudent'", String.class);
        assertNotEquals("TestPass123!", hash); assertTrue(encoder.matches("TestPass123!", hash));
        mvc.perform(get("/api/auth/me").session(c.session())).andExpect(status().isUnauthorized());
    }
    @Test void duplicatesReturnDistinctConflicts() throws Exception {
        var c = client(null); register(c);
        assertEquals("USERNAME_EXISTS", json.readTree(postJson("/api/auth/register", ACCOUNT, c,409).getResponse().getContentAsString()).get("code").asText());
        assertEquals("EMAIL_EXISTS", json.readTree(postJson("/api/auth/register", ACCOUNT.replace("AuthStudent", "AnotherStudent"), c,409).getResponse().getContentAsString()).get("code").asText());
    }
    @ParameterizedTest @ValueSource(strings={"short", "1234567", "password with space", "密码12345678"})
    void invalidPasswordsAreRejected(String password) throws Exception {
        var c = client(null); postJson("/api/auth/register", ACCOUNT.replace("TestPass123!",password), c,400);
    }
    @Test void nullUnknownAndInvalidFieldsAreRejected() throws Exception {
        var c=client(null);
        postJson("/api/auth/register", ACCOUNT.replace("AUTHSTUDENT@example.com", "not-email"),c,400);
        postJson("/api/auth/register", ACCOUNT.replace("AuthStudent", "invalid-name"),c,400);
        postJson("/api/auth/register", ACCOUNT.replace("\"TestPass123!\"", "null"),c,400);
        postJson("/api/auth/register", ACCOUNT.replace("}",",\"role\":\"ADMIN\"}"),c,400);
        postJson("/api/auth/login", "{}",c,400);
        postJson("/api/auth/register", ACCOUNT.replace("TestPass123!", "x".repeat(65)),c,400);
    }
    @Test void wrongPasswordAndMissingUserReturnSameError() throws Exception {
        var c=client(null); register(c);
        String input="{\"username\":\"authstudent\",\"password\":\"Incorrect123!\"}";
        var wrong=postJson("/api/auth/login",input,c,401).getResponse().getContentAsString();
        var absent=postJson("/api/auth/login",input.replace("authstudent","missingstudent"),c,401).getResponse().getContentAsString();
        assertEquals(wrong,absent); assertEquals("INVALID_CREDENTIALS",json.readTree(wrong).get("code").asText());
    }
    @Test void loginPersistsSessionRotatesIdAndCsrfAndLogoutInvalidates() throws Exception {
        var c=client(null); register(c); String oldId=c.session().getId();
        var logged=login(c); assertNotEquals(oldId,logged.session().getId());
        mvc.perform(get("/api/auth/me").session(logged.session())).andExpect(status().isOk()).andExpect(jsonPath("$.username").value("authstudent"));
        postJson("/api/auth/logout","{}",c,403); // 登录前token失效
        postJson("/api/auth/register",ACCOUNT,logged,409);
        postJson("/api/auth/login","{\"username\":\"authstudent\",\"password\":\"TestPass123!\"}",logged,409);
        mvc.perform(get("/api/admin/products").session(logged.session())).andExpect(status().isForbidden());
        postJson("/api/auth/logout","{\"unknown\":true}",logged,400);
        postJson("/api/auth/logout","{}",logged,204); assertTrue(logged.session().isInvalid());
        mvc.perform(get("/api/auth/me")).andExpect(status().isUnauthorized());
        var fresh=client(null); postJson("/api/auth/logout","{}",fresh,401);
    }
    @Test void mutationsRequireSessionBoundCsrf() throws Exception {
        mvc.perform(post("/api/auth/register").contentType("application/json").content(ACCOUNT))
                .andExpect(status().isForbidden()).andExpect(jsonPath("$.code").value("CSRF_INVALID"));
        var a=client(null); var b=client(null);
        mvc.perform(post("/api/auth/register").session(a.session()).header("X-CSRF-TOKEN",b.token()).contentType("application/json").content(ACCOUNT)).andExpect(status().isForbidden());
    }
    @Test void databaseAdminRoleIsLoadedButCannotUseCustomerRoutes() throws Exception {
        var c=client(null);
        // 直接准备测试管理员，避免在同一测试事务中绕过Mapper更新其已缓存的对象。
        jdbc.update("INSERT INTO app_user(username,email,password_hash,role,created_at,updated_at) VALUES(?,?,?,'ADMIN',NOW(3),NOW(3))",
                "authstudent", "authstudent@example.com", encoder.encode("TestPass123!"));
        var logged=login(c);
        mvc.perform(get("/api/auth/me").session(logged.session())).andExpect(status().isOk()).andExpect(jsonPath("$.role").value("ADMIN"));
        mvc.perform(get("/api/admin/products").session(logged.session())).andExpect(status().isOk()).andExpect(jsonPath("$.total").value(18)); // 管理商品接口现已实现
        mvc.perform(get("/api/cart/items").session(logged.session())).andExpect(status().isForbidden());
    }
    @Test void authenticationErasesCredentialsAndFailedLoginStaysAnonymous() throws Exception {
        var c=client(null); register(c);
        postJson("/api/auth/login","{\"username\":\"authstudent\",\"password\":\"Incorrect123!\"}",c,401);
        mvc.perform(get("/api/auth/me").session(c.session())).andExpect(status().isUnauthorized());
        var logged=login(c);
        var context=(org.springframework.security.core.context.SecurityContext)logged.session().getAttribute("SPRING_SECURITY_CONTEXT");
        assertNull(context.getAuthentication().getCredentials());
        assertNull(((org.springframework.security.core.userdetails.UserDetails)context.getAuthentication().getPrincipal()).getPassword());
    }
}
