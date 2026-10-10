package com.campus.stationery.order;
import com.campus.stationery.auth.model.*;
import com.campus.stationery.order.service.OrderService;
import com.fasterxml.jackson.databind.*;
import java.time.LocalDateTime;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.test.web.servlet.MockMvc;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest @AutoConfigureMockMvc @ActiveProfiles("test") @Transactional
class ConfirmReceiptTest {
    @Autowired MockMvc mvc;@Autowired JdbcTemplate jdbc;@Autowired ObjectMapper json;@Autowired OrderService orders;
    OrderLifecycleTest fixture;
    @BeforeEach void setup(){fixture=new OrderLifecycleTest();fixture.mvc=mvc;fixture.jdbc=jdbc;fixture.json=json;fixture.setup();}
    String create() throws Exception {return fixture.create().get("id").asText();}
    JsonNode confirm(String id,int expected) throws Exception {return json.readTree(mvc.perform(post("/api/orders/"+id+"/confirm-receipt").with(user(fixture.owner)).with(csrf()).contentType("application/json").content("{}")).andExpect(status().is(expected)).andReturn().getResponse().getContentAsString());}
    @Test void completesOnceAndPreservesAmountsInventoryAndTask() throws Exception {
        String id=create();fixture.action(id,"mock-payment",200);orders.ship(Long.parseLong(id));
        mvc.perform(get("/api/orders/"+id).with(user(fixture.owner))).andExpect(jsonPath("$.allowedActions[0]").value("CONFIRM_RECEIPT"));
        var result=confirm(id,200);assertEquals("COMPLETED",result.get("status").asText());assertFalse(result.get("completedAt").isNull());assertTrue(result.get("completedAt").asText().endsWith("+08:00"));assertTrue(result.get("allowedActions").isEmpty());assertEquals("25.00",result.get("totalAmount").asText());assertEquals(result,confirm(id,200));
        assertEquals(28,jdbc.queryForObject("SELECT stock FROM product WHERE id=105",Integer.class));assertEquals(1,jdbc.queryForObject("SELECT COUNT(*) FROM email_notification WHERE order_id=?",Integer.class,id));assertEquals("PENDING",jdbc.queryForObject("SELECT status FROM email_notification WHERE order_id=?",String.class,id));
        mvc.perform(get("/api/orders?status=COMPLETED").with(user(fixture.owner))).andExpect(jsonPath("$.total").value(1));mvc.perform(get("/api/admin/orders/"+id).with(user("admin").roles("ADMIN"))).andExpect(jsonPath("$.status").value("COMPLETED")).andExpect(jsonPath("$.completedAt").value(result.get("completedAt").asText()));
    }
    @Test void onlyShippedCanComplete() throws Exception {
        String id=create();assertEquals("INVALID_ORDER_STATE",confirm(id,409).get("code").asText());fixture.action(id,"mock-payment",200);confirm(id,409);
        String cancelled=create();fixture.action(cancelled,"cancel",200);confirm(cancelled,409);confirm("9223372036854775807",404);
        assertNull(jdbc.queryForObject("SELECT completed_at FROM orders WHERE id=?",java.sql.Timestamp.class,id));
    }
    @Test void ownershipRoleCsrfAndPayloadChecked() throws Exception {
        String id=create();fixture.action(id,"mock-payment",200);orders.ship(Long.parseLong(id));String path="/api/orders/"+id+"/confirm-receipt";
        mvc.perform(post(path).with(user(fixture.other)).with(csrf()).contentType("application/json").content("{}")).andExpect(status().isNotFound());
        mvc.perform(post(path).with(user("admin").roles("ADMIN")).with(csrf()).contentType("application/json").content("{}")).andExpect(status().isForbidden());
        mvc.perform(post(path).with(csrf()).contentType("application/json").content("{}")).andExpect(status().isUnauthorized());
        mvc.perform(post(path).with(user(fixture.owner)).contentType("application/json").content("{}")).andExpect(status().isForbidden());
        for(String body:new String[]{"{\"status\":\"COMPLETED\"}","null","[]"})mvc.perform(post(path).with(user(fixture.owner)).with(csrf()).contentType("application/json").content(body)).andExpect(status().isBadRequest());
        mvc.perform(post("/api/orders/0/confirm-receipt").with(user(fixture.owner)).with(csrf()).contentType("application/json").content("{}")).andExpect(status().isBadRequest());
        assertEquals("SHIPPED",jdbc.queryForObject("SELECT status FROM orders WHERE id=?",String.class,id));
    }
}
