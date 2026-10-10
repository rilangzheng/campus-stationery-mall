package com.campus.stationery.catalog;

import com.fasterxml.jackson.databind.*;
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

@SpringBootTest @AutoConfigureMockMvc @ActiveProfiles("test") @Transactional
class AdminProductTest {
    @Autowired MockMvc mvc; @Autowired ObjectMapper json; @Autowired JdbcTemplate jdbc;
    String body="{\"categoryId\":\"1\",\"name\":\"实验%商品\",\"specification\":\"单支\",\"price\":\"8.50\"}";
    JsonNode create(String value,int expected) throws Exception {
        return json.readTree(mvc.perform(post("/api/admin/products").with(user("admin").roles("ADMIN")).with(csrf()).contentType("application/json").content(value)).andExpect(status().is(expected)).andReturn().getResponse().getContentAsString());
    }
    JsonNode patch(String id,String value,int expected) throws Exception {
        return json.readTree(mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch("/api/admin/products/"+id).with(user("admin").roles("ADMIN")).with(csrf()).contentType("application/json").content(value)).andExpect(status().is(expected)).andReturn().getResponse().getContentAsString());
    }
    @Test void createDefaultsEditAndSaleVisibility() throws Exception {
        var created=create(body,201);String id=created.get("id").asText();assertTrue(created.get("id").isTextual());
        assertEquals("OFF_SALE",created.get("status").asText());assertEquals(0,created.get("stock").asInt());assertEquals("",created.get("description").asText());assertTrue(created.get("imagePath").isNull());
        mvc.perform(get("/api/products/"+id)).andExpect(status().isNotFound());
        var edited=patch(id,"{\"categoryId\":\"2\",\"name\":\"  实验更新商品  \",\"price\":\"9.99\",\"stock\":20,\"expectedStock\":0,\"status\":\"ON_SALE\"}",200);
        assertEquals("纸品本册",edited.get("categoryName").asText());assertEquals("实验更新商品",edited.get("name").asText());assertEquals("单支",edited.get("specification").asText());
        mvc.perform(get("/api/products/"+id)).andExpect(status().isOk()).andExpect(jsonPath("$.stock").value(20)).andExpect(jsonPath("$.price").value("9.99"));
        patch(id,"{\"status\":\"OFF_SALE\"}",200);mvc.perform(get("/api/products/"+id)).andExpect(status().isNotFound());
        mvc.perform(get("/api/admin/products/"+id).with(user("admin").roles("ADMIN"))).andExpect(status().isOk());
    }
    @Test void listIncludesOffSaleAndSupportsPagingAndLiteralSearch() throws Exception {
        var made=create(body,201);
        mvc.perform(get("/api/admin/products?size=1").with(user("admin").roles("ADMIN"))).andExpect(status().isOk()).andExpect(jsonPath("$.total").value(19)).andExpect(jsonPath("$.items[0].id").value(made.get("id").asText()));
        mvc.perform(get("/api/admin/products?status=OFF_SALE").with(user("admin").roles("ADMIN"))).andExpect(jsonPath("$.total").value(3));
        mvc.perform(get("/api/admin/products?status=ON_SALE&categoryId=2&keyword=横线笔记本").with(user("admin").roles("ADMIN"))).andExpect(jsonPath("$.total").value(2));
        mvc.perform(get("/api/admin/products").param("keyword","%").with(user("admin").roles("ADMIN"))).andExpect(jsonPath("$.total").value(1));
        mvc.perform(get("/api/admin/products?page=100").with(user("admin").roles("ADMIN"))).andExpect(jsonPath("$.total").value(19)).andExpect(jsonPath("$.items").isEmpty());
        for(String query:new String[]{"status=BAD","status=ON_SALE&status=OFF_SALE","size=51","page=0","other=1"})mvc.perform(get("/api/admin/products?"+query).with(user("admin").roles("ADMIN"))).andExpect(status().isBadRequest());
    }
    @Test void staleStockDoesNotOverwriteOrderOrOtherFields() throws Exception {
        jdbc.update("UPDATE product SET stock=28 WHERE id=105");
        assertEquals("STOCK_CHANGED",patch("105","{\"name\":\"不能覆盖\",\"stock\":40,\"expectedStock\":30}",409).get("code").asText());
        assertEquals(28,jdbc.queryForObject("SELECT stock FROM product WHERE id=105",Integer.class));
        assertNotEquals("不能覆盖",jdbc.queryForObject("SELECT name FROM product WHERE id=105",String.class));
        patch("105","{\"status\":\"OFF_SALE\"}",200);assertEquals(28,jdbc.queryForObject("SELECT stock FROM product WHERE id=105",Integer.class));
        patch("105","{\"stock\":40,\"expectedStock\":28}",200);
    }
    @Test void strictFieldsAndBoundaries() throws Exception {
        for(String value:new String[]{"{}",body.replace("8.50","0.00"),body.replace("8.50","1.001"),body.replace("8.50","100000000.00"),body.replace("\"8.50\"","8.50"),body.replace("单支"," "),body.replace("实验%商品","字".repeat(101)),body.replace("\"1\"","1"),body.replace("}",",\"imagePath\":\"https://evil.test/a.png\"}"),body.replace("}",",\"stock\":null}"),body.replace("}",",\"stock\":1.5}"),body.replace("}",",\"stock\":1000001}"),body.replace("}",",\"role\":\"ADMIN\"}"),body.replace("}",",\"description\":\""+"字".repeat(5001)+"\"}")})create(value,400);
        for(String value:new String[]{"{}","{\"name\":null}","{\"stock\":10}","{\"expectedStock\":30}","{\"stock\":10,\"expectedStock\":-1}","{\"status\":\"BAD\"}","{\"price\":null}","{\"description\":null}"})patch("105",value,400);
        assertEquals("0.01",create(body.replace("8.50","0.01"),201).get("price").asText());
        assertEquals("99999999.99",create(body.replace("8.50","99999999.99"),201).get("price").asText());
        patch("105","{\"imagePath\":null}",200);
    }
    @Test void notFoundAndPermissions() throws Exception {
        create(body.replace("\"1\"","\"999999\""),404);patch("999999","{\"name\":\"x\"}",404);patch("105","{\"categoryId\":\"999999\"}",404);patch("0","{\"name\":\"x\"}",400);
        mvc.perform(get("/api/admin/products")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/admin/products").with(user("student").roles("CUSTOMER"))).andExpect(status().isForbidden());
        mvc.perform(post("/api/admin/products").with(user("admin").roles("ADMIN")).contentType("application/json").content(body)).andExpect(status().isForbidden());
        mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch("/api/admin/products/105").with(user("student").roles("CUSTOMER")).with(csrf()).contentType("application/json").content("{\"status\":\"OFF_SALE\"}")).andExpect(status().isForbidden());
    }
}
