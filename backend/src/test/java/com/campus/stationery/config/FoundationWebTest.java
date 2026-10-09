package com.campus.stationery.config;

import com.campus.stationery.StationeryApplication;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RestController;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

// AI辅助初稿；校验安全边界，ProbeController仅存在于测试，不进入生产应用。
@WebMvcTest(FoundationWebTest.ProbeController.class)
@ContextConfiguration(classes = StationeryApplication.class)
@Import({SecurityConfig.class, JsonConfig.class, FoundationWebTest.ProbeController.class})
class FoundationWebTest {
    @Autowired MockMvc mvc;

    @Test void publicCatalogReadIsAllowed() throws Exception {
        mvc.perform(get("/api/products")).andExpect(status().isOk());
    }
    @Test void anonymousAdminRequestGetsJson401() throws Exception {
        mvc.perform(get("/api/admin/probe")).andExpect(status().isUnauthorized())
                .andExpect(content().contentTypeCompatibleWith("application/json"))
                .andExpect(jsonPath("$.code").value("UNAUTHENTICATED"))
                .andExpect(jsonPath("$.fieldErrors").isMap());
    }
    @Test void customerCannotAccessAdminEndpoint() throws Exception {
        mvc.perform(get("/api/admin/probe").with(user("student").roles("CUSTOMER")))
                .andExpect(status().isForbidden()).andExpect(jsonPath("$.code").value("FORBIDDEN"));
    }
    @Test void unknownEndpointRemainsClosedEvenForAdmin() throws Exception {
        mvc.perform(get("/api/unplanned").with(user("admin").roles("ADMIN")))
                .andExpect(status().isForbidden());
    }
    @Test void mutationWithoutCsrfIsRejected() throws Exception {
        mvc.perform(post("/api/admin/probe").with(user("admin").roles("ADMIN")))
                .andExpect(status().isForbidden()).andExpect(jsonPath("$.code").value("CSRF_INVALID"));
    }
    @Test void authenticatedAdminWithCsrfCanReachConfiguredRoute() throws Exception {
        mvc.perform(post("/api/admin/probe").with(user("admin").roles("ADMIN")).with(csrf()))
                .andExpect(status().isOk());
    }

    @RestController
    static class ProbeController {
        @GetMapping("/api/products") String products() { return "test only"; }
        @GetMapping("/api/admin/probe") String admin() { return "test only"; }
        @PostMapping("/api/admin/probe") String mutate() { return "test only"; }
    }
}
