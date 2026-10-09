package com.campus.stationery.cart;

import com.campus.stationery.auth.model.*;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.LocalDateTime;
import org.junit.jupiter.api.*;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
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

// AI辅助：真实MySQL，夹具及商品状态修改随测试事务回滚。
@SpringBootTest @AutoConfigureMockMvc @ActiveProfiles("test") @Transactional
class CartIntegrationTest {
    @Autowired MockMvc mvc; @Autowired JdbcTemplate jdbc; @Autowired ObjectMapper json;
    AppPrincipal owner, other;
    @BeforeEach void setup() {
        owner = account("cart_owner"); other = account("cart_other");
    }
    AppPrincipal account(String username) {
        jdbc.update("INSERT INTO app_user(username,email,password_hash,role,created_at,updated_at) VALUES(?,?,'test-hash','CUSTOMER',NOW(3),NOW(3))",username,username+"@example.com");
        long id=jdbc.queryForObject("SELECT id FROM app_user WHERE username=?",Long.class,username);
        return new AppPrincipal(new UserAccount(id,username,username+"@example.com","test-hash","CUSTOMER",LocalDateTime.now()));
    }
    MvcResult add(String id,int quantity,int status) throws Exception {
        return mvc.perform(post("/api/cart/items").with(user(owner)).with(csrf()).contentType("application/json")
                .content("{\"productId\":\""+id+"\",\"quantity\":"+quantity+"}")).andExpect(status().is(status)).andReturn();
    }
    String itemId(MvcResult result) throws Exception {return json.readTree(result.getResponse().getContentAsString()).get("id").asText();}
    @Test void emptyThenAddMergeAndDelete() throws Exception {
        mvc.perform(get("/api/cart/items").with(user(owner))).andExpect(status().isOk()).andExpect(jsonPath("$.items").isEmpty());
        var added=add("105",2,201);String id=itemId(added);
        var body=json.readTree(added.getResponse().getContentAsString());
        assertEquals("25.00",body.get("lineTotal").asText()); assertTrue(body.get("available").asBoolean()); assertTrue(body.get("product").get("id").isTextual());
        assertEquals(id,itemId(add("105",3,200)));
        mvc.perform(get("/api/cart/items").with(user(owner))).andExpect(jsonPath("$.items.length()").value(1)).andExpect(jsonPath("$.items[0].quantity").value(5)).andExpect(jsonPath("$.items[0].lineTotal").value("62.50"));
        assertEquals(30,jdbc.queryForObject("SELECT stock FROM product WHERE id=105",Integer.class));
        mvc.perform(delete("/api/cart/items/"+id).with(user(owner)).with(csrf())).andExpect(status().isNoContent());
        mvc.perform(delete("/api/cart/items/"+id).with(user(owner)).with(csrf())).andExpect(status().isNotFound());
    }
    @Test void patchReplacesQuantityAndOtherUserCannotReadModifyOrDelete() throws Exception {
        String id=itemId(add("101",2,201));
        mvc.perform(get("/api/cart/items").with(user(other))).andExpect(jsonPath("$.items").isEmpty());
        mvc.perform(patch("/api/cart/items/"+id).with(user(other)).with(csrf()).contentType("application/json").content("{\"quantity\":5}")).andExpect(status().isNotFound());
        mvc.perform(delete("/api/cart/items/"+id).with(user(other)).with(csrf())).andExpect(status().isNotFound());
        mvc.perform(patch("/api/cart/items/"+id).with(user(owner)).with(csrf()).contentType("application/json").content("{\"quantity\":5}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.quantity").value(5));
    }
    @Test void shortageIsVisibleAndOffSaleItemCanBeUpdatedAndDeleted() throws Exception {
        var added=add("107",2,201); String id=itemId(added);
        assertFalse(json.readTree(added.getResponse().getContentAsString()).get("available").asBoolean());
        jdbc.update("UPDATE product SET status='OFF_SALE' WHERE id=107");
        mvc.perform(get("/api/cart/items").with(user(owner))).andExpect(jsonPath("$.items[0].product.status").value("OFF_SALE")).andExpect(jsonPath("$.items[0].available").value(false));
        mvc.perform(patch("/api/cart/items/"+id).with(user(owner)).with(csrf()).contentType("application/json").content("{\"quantity\":3}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.quantity").value(3)).andExpect(jsonPath("$.available").value(false));
        mvc.perform(delete("/api/cart/items/"+id).with(user(owner)).with(csrf())).andExpect(status().isNoContent());
    }
    @Test void mergeOver99RollsBackAndUnavailableProductIsRejected() throws Exception {
        add("101",99,201);
        assertEquals("QUANTITY_LIMIT_EXCEEDED",json.readTree(add("101",1,409).getResponse().getContentAsString()).get("code").asText());
        assertEquals(99,jdbc.queryForObject("SELECT quantity FROM cart_item WHERE user_id=?",Integer.class,owner.id()));
        add("104",1,409); add("99999",1,404);
    }
    @ParameterizedTest @ValueSource(strings={"0","100","-1","1.5","\"2\"","null"})
    void invalidQuantityRejected(String value) throws Exception {
        mvc.perform(post("/api/cart/items").with(user(owner)).with(csrf()).contentType("application/json")
                .content("{\"productId\":\"101\",\"quantity\":"+value+"}")).andExpect(status().isBadRequest());
    }
    @Test void unknownFieldsIdsAndMissingCsrfAreRejected() throws Exception {
        mvc.perform(post("/api/cart/items").with(user(owner)).contentType("application/json").content("{\"productId\":\"101\",\"quantity\":1}")).andExpect(status().isForbidden());
        mvc.perform(post("/api/cart/items").with(user(owner)).with(csrf()).contentType("application/json").content("{\"productId\":\"101\",\"quantity\":1,\"userId\":\"2\"}")).andExpect(status().isBadRequest());
        add("0",1,400); add("9223372036854775808",1,400);
        mvc.perform(patch("/api/cart/items/0").with(user(owner)).with(csrf()).contentType("application/json").content("{\"quantity\":1}")).andExpect(status().isBadRequest());
        mvc.perform(get("/api/cart/items")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/cart/items").with(user("admin").roles("ADMIN"))).andExpect(status().isForbidden());
    }
    @Test void listUsesCurrentPriceAndStableRecentFirstOrder() throws Exception {
        add("101",1,201); add("105",2,201);
        jdbc.update("UPDATE product SET price=12.75 WHERE id=105");
        mvc.perform(get("/api/cart/items").with(user(owner))).andExpect(status().isOk())
                .andExpect(jsonPath("$.items[0].product.id").value("105"))
                .andExpect(jsonPath("$.items[0].product.price").value("12.75"))
                .andExpect(jsonPath("$.items[0].lineTotal").value("25.50"));
    }
    @Test void malformedPatchDoesNotChangeQuantity() throws Exception {
        String id=itemId(add("101",2,201));
        for(String body:new String[]{"{\"quantity\":0}","{\"quantity\":100}","{\"quantity\":1.5}","{\"quantity\":\"2\"}","{}","{\"quantity\":1,\"userId\":\"2\"}"})
            mvc.perform(patch("/api/cart/items/"+id).with(user(owner)).with(csrf()).contentType("application/json").content(body)).andExpect(status().isBadRequest());
        assertEquals(2,jdbc.queryForObject("SELECT quantity FROM cart_item WHERE user_id=?",Integer.class,owner.id()));
    }
}
