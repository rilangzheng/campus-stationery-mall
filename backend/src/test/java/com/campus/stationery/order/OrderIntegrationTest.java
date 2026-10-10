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

// AI辅助：真实MySQL中的事务、库存及历史快照验证；每例夹具回滚。
@SpringBootTest @AutoConfigureMockMvc @ActiveProfiles("test") @Transactional
class OrderIntegrationTest {
    @Autowired MockMvc mvc; @Autowired JdbcTemplate jdbc; @Autowired ObjectMapper json;
    AppPrincipal owner,other;
    @BeforeEach void setup() {owner=account("order_owner");other=account("order_other");}
    AppPrincipal account(String name) {
        jdbc.update("INSERT INTO app_user(username,email,password_hash,role,created_at,updated_at) VALUES(?,?,'test-hash','CUSTOMER',NOW(3),NOW(3))",name,name+"@example.com");
        long id=jdbc.queryForObject("SELECT id FROM app_user WHERE username=?",Long.class,name);
        return new AppPrincipal(new UserAccount(id,name,name+"@example.com","test-hash","CUSTOMER",LocalDateTime.now()));
    }
    void cart(int product,int quantity) {jdbc.update("INSERT INTO cart_item(user_id,product_id,quantity,created_at,updated_at) VALUES(?,?,?,NOW(3),NOW(3))",owner.id(),product,quantity);}
    String body(String key,String items) {return "{\"requestKey\":\""+key+"\",\"items\":"+items+",\"receiver\":{\"name\":\" 演示顾客 \",\"phone\":\"00000000000\",\"address\":\" 校园A栋 \"}}";}
    String items(int id,int quantity) {return "[{\"productId\":\""+id+"\",\"quantity\":"+quantity+"}]";}
    JsonNode create(String body,int expected) throws Exception {return json.readTree(mvc.perform(post("/api/orders").with(user(owner)).with(csrf()).contentType("application/json").content(body)).andExpect(status().is(expected)).andReturn().getResponse().getContentAsString());}
    @Test void createDeductsStockClearsOnlySelectedAndPreservesSnapshots() throws Exception {
        cart(105,2);cart(101,1);
        var order=create(body(UUID.randomUUID().toString(),items(105,2)),201);
        String id=order.get("id").asText();assertEquals("25.00",order.get("totalAmount").asText());
        assertEquals("PENDING_PAYMENT",order.get("status").asText());assertEquals("演示顾客",order.at("/receiver/name").asText());
        assertEquals("order_owner@example.com",order.get("notificationEmail").asText());assertTrue(order.get("paidAt").isNull());assertEquals(2,order.get("allowedActions").size());
        assertEquals(28,jdbc.queryForObject("SELECT stock FROM product WHERE id=105",Integer.class));
        assertEquals(101,jdbc.queryForObject("SELECT product_id FROM cart_item WHERE user_id=?",Integer.class,owner.id()));
        jdbc.update("UPDATE product SET name='改名商品',price=20 WHERE id=105");
        mvc.perform(get("/api/orders/"+id).with(user(owner))).andExpect(status().isOk()).andExpect(jsonPath("$.items[0].unitPrice").value("12.50"))
                .andExpect(jsonPath("$.items[0].productName").value(order.at("/items/0/productName").asText()));
        mvc.perform(get("/api/orders/"+id).with(user(other))).andExpect(status().isNotFound());
    }
    @Test void canonicalRetryReturnsOriginalDespiteChangedCartPriceAndEmail() throws Exception {
        cart(105,3);String key=UUID.randomUUID().toString();
        var original=create(body(key,items(105,3)),201);
        jdbc.update("UPDATE product SET price=30,status='OFF_SALE' WHERE id=105");
        jdbc.update("UPDATE app_user SET email='changed@example.com' WHERE id=?",owner.id());
        var retry=create(body(key.toUpperCase(),"[{\"productId\":\"0105\",\"quantity\":1},{\"productId\":\"105\",\"quantity\":2}]"),200);
        assertEquals(original,retry);assertEquals(27,jdbc.queryForObject("SELECT stock FROM product WHERE id=105",Integer.class));
        assertEquals("IDEMPOTENCY_CONFLICT",create(body(key,items(105,2)),409).get("code").asText());
    }
    @Test void shortageRollsBackWholeOrder() throws Exception {
        cart(105,2);cart(107,1);
        assertEquals("INSUFFICIENT_STOCK",create(body(UUID.randomUUID().toString(),"[{\"productId\":\"105\",\"quantity\":2},{\"productId\":\"107\",\"quantity\":1}]"),409).get("code").asText());
        assertEquals(30,jdbc.queryForObject("SELECT stock FROM product WHERE id=105",Integer.class));
        assertEquals(2,jdbc.queryForObject("SELECT COUNT(*) FROM cart_item WHERE user_id=?",Integer.class,owner.id()));
        assertEquals(0,jdbc.queryForObject("SELECT COUNT(*) FROM orders WHERE user_id=?",Integer.class,owner.id()));
    }
    @Test void changedCartOffSaleAndAmountOverflowRejected() throws Exception {
        cart(105,2);String key=UUID.randomUUID().toString();
        assertEquals("CART_CHANGED",create(body(key,items(105,1)),409).get("code").asText());
        jdbc.update("UPDATE product SET status='OFF_SALE' WHERE id=105");
        assertEquals("PRODUCT_UNAVAILABLE",create(body(key,items(105,2)),409).get("code").asText());
        jdbc.update("UPDATE product SET status='ON_SALE',price=99999999.99 WHERE id=105");
        assertEquals("AMOUNT_LIMIT_EXCEEDED",create(body(key,items(105,2)),409).get("code").asText());
        assertEquals(30,jdbc.queryForObject("SELECT stock FROM product WHERE id=105",Integer.class));
    }
    @Test void invalidInputRejectedBeforeWrites() throws Exception {
        String good=body(UUID.randomUUID().toString(),items(105,1));
        for(String bad:new String[]{body("bad",items(105,1)),body(UUID.randomUUID().toString(),"[]"),good.replace("00000000000","abc"),good.replace("quantity\":1","quantity\":100"),good.replace("quantity\":1","quantity\":\"1\""),good.replace("演示顾客"," "),good.replace("校园A栋"," "),good.replace("\"105\"","\"0\""),good.replace("\"receiver\"","\"totalAmount\":0,\"receiver\""),body(UUID.randomUUID().toString(),"[null]"),body(UUID.randomUUID().toString(),"[{\"productId\":\"105\",\"quantity\":99},{\"productId\":\"105\",\"quantity\":1}]" )}) create(bad,400);
        assertEquals(0,jdbc.queryForObject("SELECT COUNT(*) FROM orders WHERE user_id=?",Integer.class,owner.id()));
    }
    @Test void securityAndUnknownOrder() throws Exception {
        String input=body(UUID.randomUUID().toString(),items(105,1));
        mvc.perform(post("/api/orders").contentType("application/json").content(input)).andExpect(status().isForbidden());
        mvc.perform(post("/api/orders").with(csrf()).contentType("application/json").content(input)).andExpect(status().isUnauthorized());
        mvc.perform(post("/api/orders").with(user(owner)).contentType("application/json").content(input)).andExpect(status().isForbidden());
        mvc.perform(post("/api/orders").with(user("admin").roles("ADMIN")).with(csrf()).contentType("application/json").content(input)).andExpect(status().isForbidden());
        mvc.perform(get("/api/orders/999999").with(user(owner))).andExpect(status().isNotFound());
        mvc.perform(get("/api/orders/0").with(user(owner))).andExpect(status().isBadRequest());
    }
}
