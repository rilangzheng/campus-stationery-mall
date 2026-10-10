package com.campus.stationery.catalog;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

// 真实MySQL验证；每个测试事务回滚，不改演示分类。
@SpringBootTest @AutoConfigureMockMvc @ActiveProfiles("test") @Transactional
class AdminCategoryTest {
    @Autowired MockMvc mvc; @Autowired ObjectMapper json; @Autowired JdbcTemplate jdbc;
    String create(String body) throws Exception {
        var data=json.readTree(mvc.perform(post("/api/admin/categories").with(user("admin").roles("ADMIN")).with(csrf()).contentType("application/json").content(body))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString());
        assertTrue(data.get("id").isTextual()); return data.get("id").asText();
    }
    @Test void createPatchListDeleteAndPublicVisibility() throws Exception {
        String id=create("{\"name\":\"  实验分类  \"}");
        assertEquals(0,jdbc.queryForObject("SELECT sort_order FROM category WHERE id=?",Integer.class,id));
        mvc.perform(patch("/api/admin/categories/"+id).with(user("admin").roles("ADMIN")).with(csrf()).contentType("application/json").content("{\"name\":\"实验分类更新\",\"sortOrder\":0}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.name").value("实验分类更新")).andExpect(jsonPath("$.createdAt").exists());
        mvc.perform(get("/api/admin/categories").with(user("admin").roles("ADMIN"))).andExpect(status().isOk()).andExpect(jsonPath("$.items[0].id").value(id));
        mvc.perform(get("/api/categories")).andExpect(jsonPath("$.items[0].name").value("实验分类更新"));
        mvc.perform(patch("/api/admin/categories/"+id).with(user("admin").roles("ADMIN")).with(csrf()).contentType("application/json").content("{\"sortOrder\":9999}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.name").value("实验分类更新")).andExpect(jsonPath("$.sortOrder").value(9999));
        mvc.perform(delete("/api/admin/categories/"+id).with(user("admin").roles("ADMIN")).with(csrf())).andExpect(status().isNoContent());
        assertEquals(0,jdbc.queryForObject("SELECT COUNT(*) FROM category WHERE id=?",Integer.class,id));
        mvc.perform(delete("/api/admin/categories/"+id).with(user("admin").roles("ADMIN")).with(csrf())).andExpect(status().isNotFound());
    }
    @Test void duplicateNamesRespectDatabaseCollationAndRollback() throws Exception {
        String id=create("{\"name\":\"LabUnique\",\"sortOrder\":5}");
        mvc.perform(post("/api/admin/categories").with(user("admin").roles("ADMIN")).with(csrf()).contentType("application/json").content("{\"name\":\"labunique\"}"))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("CATEGORY_NAME_EXISTS"));
        mvc.perform(patch("/api/admin/categories/"+id).with(user("admin").roles("ADMIN")).with(csrf()).contentType("application/json").content("{\"name\":\"书写用品\",\"sortOrder\":99}"))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("CATEGORY_NAME_EXISTS"));
        assertEquals(5,jdbc.queryForObject("SELECT sort_order FROM category WHERE id=?",Integer.class,id));
    }
    @Test void cannotDeleteCategoryWithOffSaleOrOnSaleProducts() throws Exception {
        for(String id:new String[]{"1","2"})mvc.perform(delete("/api/admin/categories/"+id).with(user("admin").roles("ADMIN")).with(csrf()))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("CATEGORY_NOT_EMPTY"));
        jdbc.update("UPDATE product SET status='OFF_SALE' WHERE category_id=1");
        mvc.perform(delete("/api/admin/categories/1").with(user("admin").roles("ADMIN")).with(csrf())).andExpect(status().isConflict());
    }
    @Test void strictBodiesIdsAndNotFound() throws Exception {
        for(String body:new String[]{"{}","{\"name\":\"  \"}","{\"name\":null}","{\"name\":\"x\",\"sortOrder\":null}","{\"name\":\"x\",\"sortOrder\":-1}","{\"name\":\"x\",\"sortOrder\":10000}","{\"name\":\"x\",\"sortOrder\":1.5}","{\"name\":\"x\",\"sortOrder\":\"1\"}","{\"name\":\"x\",\"role\":\"ADMIN\"}","{\"name\":\""+"字".repeat(51)+"\"}"})
            mvc.perform(post("/api/admin/categories").with(user("admin").roles("ADMIN")).with(csrf()).contentType("application/json").content(body)).andExpect(status().isBadRequest());
        for(String body:new String[]{"{}","{\"name\":null}","{\"sortOrder\":null}","{\"name\":\" \"}","{\"sortOrder\":-1}","{\"unknown\":1}"})
            mvc.perform(patch("/api/admin/categories/1").with(user("admin").roles("ADMIN")).with(csrf()).contentType("application/json").content(body)).andExpect(status().isBadRequest());
        mvc.perform(patch("/api/admin/categories/999999").with(user("admin").roles("ADMIN")).with(csrf()).contentType("application/json").content("{\"name\":\"x\"}")).andExpect(status().isNotFound());
        for(String id:new String[]{"0","-1","abc","9223372036854775808"})mvc.perform(delete("/api/admin/categories/"+id).with(user("admin").roles("ADMIN")).with(csrf())).andExpect(status().isBadRequest());
    }
    @Test void requiresAdminAndCsrf() throws Exception {
        mvc.perform(get("/api/admin/categories")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/admin/categories").with(user("student").roles("CUSTOMER"))).andExpect(status().isForbidden());
        mvc.perform(post("/api/admin/categories").with(user("admin").roles("ADMIN")).contentType("application/json").content("{\"name\":\"x\"}"))
                .andExpect(status().isForbidden()).andExpect(jsonPath("$.code").value("CSRF_INVALID"));
        for(var builder:new org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder[]{post("/api/admin/categories"),patch("/api/admin/categories/1"),delete("/api/admin/categories/1")})
            mvc.perform(builder.with(user("student").roles("CUSTOMER")).with(csrf()).contentType("application/json").content("{\"name\":\"x\"}")).andExpect(status().isForbidden());
    }
}
