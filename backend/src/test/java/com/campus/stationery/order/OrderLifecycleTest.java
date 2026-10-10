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

// AI辅助：真实MySQL中的状态、时间、金额、归属与分页验证。
@SpringBootTest @AutoConfigureMockMvc @ActiveProfiles("test") @Transactional
class OrderLifecycleTest {
    @Autowired MockMvc mvc; @Autowired JdbcTemplate jdbc; @Autowired ObjectMapper json;
    AppPrincipal owner,other;
    @BeforeEach void setup(){owner=account("life_owner");other=account("life_other");}
    AppPrincipal account(String name){
        jdbc.update("INSERT INTO app_user(username,email,password_hash,role,created_at,updated_at) VALUES(?,?,'test-hash','CUSTOMER',NOW(3),NOW(3))",name,name+"@example.com");
        long id=jdbc.queryForObject("SELECT id FROM app_user WHERE username=?",Long.class,name);
        return new AppPrincipal(new UserAccount(id,name,name+"@example.com","test-hash","CUSTOMER",LocalDateTime.now()));
    }
    JsonNode create() throws Exception {
        jdbc.update("INSERT INTO cart_item(user_id,product_id,quantity,created_at,updated_at) VALUES(?,105,2,NOW(3),NOW(3))",owner.id());
        String body="{\"requestKey\":\""+UUID.randomUUID()+"\",\"items\":[{\"productId\":\"105\",\"quantity\":2}],\"receiver\":{\"name\":\"演示\",\"phone\":\"00000000000\",\"address\":\"校园A栋\"}}";
        return json.readTree(mvc.perform(post("/api/orders").with(user(owner)).with(csrf()).contentType("application/json").content(body)).andExpect(status().isCreated()).andReturn().getResponse().getContentAsString());
    }
    JsonNode action(String id,String action,int expected) throws Exception {
        return json.readTree(mvc.perform(post("/api/orders/"+id+"/"+action).with(user(owner)).with(csrf()).contentType("application/json").content("{}")).andExpect(status().is(expected)).andReturn().getResponse().getContentAsString());
    }
    @Test void mockPaymentIsIdempotentAndCannotCancelPaidOrder() throws Exception {
        var created=create();assertEquals(2,created.get("allowedActions").size());String id=created.get("id").asText();
        var paid=action(id,"mock-payment",200);assertEquals("PAID",paid.get("status").asText());assertEquals("MOCK",paid.get("paymentMethod").asText());assertFalse(paid.get("paidAt").isNull());
        assertEquals("25.00",paid.get("totalAmount").asText());assertTrue(paid.get("allowedActions").isEmpty());
        assertEquals(paid,action(id,"mock-payment",200));
        assertEquals("INVALID_ORDER_STATE",action(id,"cancel",409).get("code").asText());
        assertEquals(28,jdbc.queryForObject("SELECT stock FROM product WHERE id=105",Integer.class));
    }
    @Test void cancellationRestoresStockExactlyOnceEvenIfOffSale() throws Exception {
        String id=create().get("id").asText();jdbc.update("UPDATE product SET status='OFF_SALE' WHERE id=105");
        var cancelled=action(id,"cancel",200);assertEquals("CANCELLED",cancelled.get("status").asText());assertFalse(cancelled.get("cancelledAt").isNull());assertTrue(cancelled.get("paidAt").isNull());
        assertEquals(cancelled,action(id,"cancel",200));assertEquals(30,jdbc.queryForObject("SELECT stock FROM product WHERE id=105",Integer.class));
        assertEquals("INVALID_ORDER_STATE",action(id,"mock-payment",409).get("code").asText());
        assertEquals(0,jdbc.queryForObject("SELECT COUNT(*) FROM cart_item WHERE user_id=?",Integer.class,owner.id()));
    }
    @Test void listIsOwnFilteredPagedStableAndOmitsContactDetails() throws Exception {
        var first=create();var second=create();String a=first.get("id").asText(),b=second.get("id").asText();action(a,"cancel",200);
        jdbc.update("UPDATE orders SET created_at='2026-10-10 08:00:00' WHERE user_id=?",owner.id());
        var data=json.readTree(mvc.perform(get("/api/orders?size=1").with(user(owner))).andExpect(status().isOk()).andReturn().getResponse().getContentAsString());
        assertEquals(2,data.get("total").asInt());assertEquals(b,data.at("/items/0/id").asText());assertFalse(data.at("/items/0").has("receiver"));assertFalse(data.at("/items/0").has("notificationEmail"));
        mvc.perform(get("/api/orders?status=CANCELLED").with(user(owner))).andExpect(jsonPath("$.total").value(1)).andExpect(jsonPath("$.items[0].id").value(a));
        mvc.perform(get("/api/orders?page=3&size=1").with(user(owner))).andExpect(jsonPath("$.items").isEmpty()).andExpect(jsonPath("$.total").value(2));
        mvc.perform(get("/api/orders").with(user(other))).andExpect(jsonPath("$.total").value(0));
    }
    @Test void invalidPagingAndActionPayloadsOrIdentityAreRejected() throws Exception {
        String id=create().get("id").asText();
        for(String query:new String[]{"page=0","size=51","page=1&page=2","status=BAD","userId=1","page=1.5"})mvc.perform(get("/api/orders?"+query).with(user(owner))).andExpect(status().isBadRequest());
        for(String action:new String[]{"mock-payment","cancel"}){
            mvc.perform(post("/api/orders/"+id+"/"+action).with(user(other)).with(csrf()).contentType("application/json").content("{}")).andExpect(status().isNotFound());
            mvc.perform(post("/api/orders/"+id+"/"+action).with(user(owner)).contentType("application/json").content("{}")).andExpect(status().isForbidden());
            mvc.perform(post("/api/orders/"+id+"/"+action).with(user(owner)).with(csrf()).contentType("application/json").content("{\"status\":\"PAID\"}")).andExpect(status().isBadRequest());
        }
        mvc.perform(get("/api/orders")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/orders").with(user("admin").roles("ADMIN"))).andExpect(status().isForbidden());
    }
    @Test void stockLimitFailureDoesNotCancelOrChangeStock() throws Exception {
        String id=create().get("id").asText();jdbc.update("UPDATE product SET stock=1000000 WHERE id=105");
        assertEquals("STOCK_LIMIT_EXCEEDED",action(id,"cancel",409).get("code").asText());
        assertEquals(1000000,jdbc.queryForObject("SELECT stock FROM product WHERE id=105",Integer.class));
        assertEquals("PENDING_PAYMENT",jdbc.queryForObject("SELECT status FROM orders WHERE id=?",String.class,id));
    }
}
