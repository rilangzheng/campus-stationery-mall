package com.campus.stationery.order;

import com.campus.stationery.auth.model.*;
import com.fasterxml.jackson.databind.*;
import java.time.LocalDateTime;
import java.util.UUID;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.*;
import org.springframework.transaction.annotation.Transactional;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest @AutoConfigureMockMvc @ActiveProfiles("test") @Transactional
class AdminOrderTest {
    @Autowired MockMvc mvc; @Autowired JdbcTemplate jdbc; @Autowired ObjectMapper json;
    AppPrincipal owner;
    @BeforeEach void setup(){
        jdbc.update("INSERT INTO app_user(username,email,password_hash,role,created_at,updated_at) VALUES('ship_owner','ship_owner@example.com','test-hash','CUSTOMER',NOW(3),NOW(3))");
        long id=jdbc.queryForObject("SELECT id FROM app_user WHERE username='ship_owner'",Long.class);
        owner=new AppPrincipal(new UserAccount(id,"ship_owner","ship_owner@example.com","test-hash","CUSTOMER",LocalDateTime.now()));
    }
    JsonNode create() throws Exception {
        jdbc.update("INSERT INTO cart_item(user_id,product_id,quantity,created_at,updated_at) VALUES(?,105,2,NOW(3),NOW(3))",owner.id());
        String body="{\"requestKey\":\""+UUID.randomUUID()+"\",\"items\":[{\"productId\":\"105\",\"quantity\":2}],\"receiver\":{\"name\":\"演示\",\"phone\":\"00000000000\",\"address\":\"校园A栋\"}}";
        return json.readTree(mvc.perform(post("/api/orders").with(user(owner)).with(csrf()).contentType("application/json").content(body)).andExpect(status().isCreated()).andReturn().getResponse().getContentAsString());
    }
    JsonNode adminGet(String path) throws Exception {return json.readTree(mvc.perform(get(path).with(user("admin").roles("ADMIN"))).andExpect(status().isOk()).andReturn().getResponse().getContentAsString());}
    JsonNode ship(String id,int statusCode) throws Exception {return json.readTree(mvc.perform(post("/api/admin/orders/"+id+"/ship").with(user("admin").roles("ADMIN")).with(csrf()).contentType("application/json").content("{}")).andExpect(status().is(statusCode)).andReturn().getResponse().getContentAsString());}
    void pay(String id) throws Exception {mvc.perform(post("/api/orders/"+id+"/mock-payment").with(user(owner)).with(csrf()).contentType("application/json").content("{}")).andExpect(status().isOk());}
    @Test void listFiltersDatesAndKeepsContactsOutOfSummary() throws Exception {
        var a=create();var b=create();pay(b.get("id").asText());
        jdbc.update("UPDATE orders SET created_at='2026-10-10 23:59:59.999' WHERE user_id=?",owner.id());
        String filter="/api/admin/orders?startDate=2026-10-10&endDate=2026-10-10";
        var list=adminGet(filter+"&size=1");assertEquals(2,list.get("total").asInt());assertEquals(b.get("id"),list.at("/items/0/id"));assertFalse(list.at("/items/0").has("receiver"));assertFalse(list.at("/items/0").has("notificationEmail"));
        assertEquals(a.get("id"),adminGet(filter+"&page=2&size=1").at("/items/0/id"));
        assertEquals(1,adminGet(filter+"&status=PAID").get("total").asInt());
        assertEquals(1,adminGet("/api/admin/orders?orderNo="+a.get("orderNo").asText()).get("total").asInt());
        assertEquals(0,adminGet("/api/admin/orders?startDate=2026-10-11&endDate=2026-10-11").get("total").asInt());
    }
    @Test void shipCreatesOneSnapshotTaskAndDoesNotChangeStock() throws Exception {
        String id=create().get("id").asText();pay(id);
        var detail=adminGet("/api/admin/orders/"+id);assertEquals("ship_owner",detail.at("/customer/username").asText());assertTrue(detail.get("notification").isNull());assertEquals("SHIP",detail.at("/allowedActions/0").asText());
        jdbc.update("UPDATE app_user SET email='changed@example.com' WHERE id=?",owner.id());
        var shipped=ship(id,200);assertEquals("SHIPPED",shipped.get("status").asText());assertFalse(shipped.get("shippedAt").isNull());assertEquals("PENDING",shipped.at("/notification/status").asText());assertEquals("ship_owner@example.com",shipped.at("/notification/recipient").asText());assertEquals(0,shipped.at("/notification/attempts").asInt());assertTrue(shipped.get("allowedActions").isEmpty());
        assertEquals(shipped,ship(id,200));assertEquals(1,jdbc.queryForObject("SELECT COUNT(*) FROM email_notification WHERE order_id=?",Integer.class,id));assertEquals(28,jdbc.queryForObject("SELECT stock FROM product WHERE id=105",Integer.class));
        mvc.perform(get("/api/orders/"+id).with(user(owner))).andExpect(jsonPath("$.status").value("SHIPPED")).andExpect(jsonPath("$.customer").doesNotExist()).andExpect(jsonPath("$.notification").doesNotExist());
        jdbc.update("UPDATE orders SET status='COMPLETED',completed_at=NOW(3) WHERE id=?",id);assertEquals("COMPLETED",ship(id,200).get("status").asText());
    }
    @Test void unpaidCancelledAndMissingCannotShip() throws Exception {
        String id=create().get("id").asText();assertEquals("INVALID_ORDER_STATE",ship(id,409).get("code").asText());
        mvc.perform(post("/api/orders/"+id+"/cancel").with(user(owner)).with(csrf()).contentType("application/json").content("{}")).andExpect(status().isOk());ship(id,409);ship("9223372036854775807",404);
        assertEquals(0,jdbc.queryForObject("SELECT COUNT(*) FROM email_notification WHERE order_id=?",Integer.class,id));
    }
    @Test void permissionsCsrfAndStrictQueries() throws Exception {
        String id=create().get("id").asText();
        mvc.perform(get("/api/admin/orders")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/admin/orders/"+id).with(user(owner))).andExpect(status().isForbidden());
        mvc.perform(post("/api/admin/orders/"+id+"/ship").with(user(owner)).with(csrf()).contentType("application/json").content("{}")).andExpect(status().isForbidden());
        mvc.perform(post("/api/admin/orders/"+id+"/ship").with(user("admin").roles("ADMIN")).contentType("application/json").content("{}")).andExpect(status().isForbidden());
        mvc.perform(post("/api/admin/orders/"+id+"/ship").with(user("admin").roles("ADMIN")).with(csrf()).contentType("application/json").content("{\"status\":\"SHIPPED\"}")).andExpect(status().isBadRequest());
        for(String q:new String[]{"page=0","size=51","status=BAD","page=1&page=2","userId=1","orderNo=abc","startDate=2026-10-10","startDate=2026-10-11&endDate=2026-10-10","startDate=2026-02-30&endDate=2026-03-01","startDate=9999-12-31&endDate=9999-12-31"})mvc.perform(get("/api/admin/orders?"+q).with(user("admin").roles("ADMIN"))).andExpect(status().isBadRequest());
    }
}
