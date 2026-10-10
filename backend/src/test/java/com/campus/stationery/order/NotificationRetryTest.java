package com.campus.stationery.order;
import com.campus.stationery.order.service.OrderService;
import com.fasterxml.jackson.databind.*;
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
class NotificationRetryTest {
 @Autowired MockMvc mvc;@Autowired JdbcTemplate jdbc;@Autowired ObjectMapper json;@Autowired OrderService orders;
 @Test void onlyFailedCanRetryAndInputIsProtected() throws Exception {
  var f=new OrderLifecycleTest();f.mvc=mvc;f.jdbc=jdbc;f.json=json;f.setup();String id=f.create().get("id").asText();f.action(id,"mock-payment",200);orders.ship(Long.parseLong(id));String path="/api/admin/orders/"+id+"/notification/retry";
  jdbc.update("UPDATE email_notification SET status='FAILED',attempts=3,next_attempt_at=NULL,last_error='发送失败' WHERE order_id=?",id);
  mvc.perform(post(path).with(user("admin").roles("ADMIN")).with(csrf()).contentType("application/json").content("{}")).andExpect(status().isOk()).andExpect(jsonPath("$.status").value("PENDING")).andExpect(jsonPath("$.attempts").value(0)).andExpect(jsonPath("$.lastError").value("发送失败"));
  mvc.perform(post(path).with(user("admin").roles("ADMIN")).with(csrf()).contentType("application/json").content("{}")).andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("NOTIFICATION_NOT_RETRYABLE"));
  mvc.perform(post(path).with(user(f.owner)).with(csrf()).contentType("application/json").content("{}")).andExpect(status().isForbidden());mvc.perform(post(path).with(user("admin").roles("ADMIN")).contentType("application/json").content("{}")).andExpect(status().isForbidden());mvc.perform(post(path).with(user("admin").roles("ADMIN")).with(csrf()).contentType("application/json").content("{\"status\":\"PENDING\"}")).andExpect(status().isBadRequest());
  mvc.perform(post("/api/admin/orders/9223372036854775807/notification/retry").with(user("admin").roles("ADMIN")).with(csrf()).contentType("application/json").content("{}")).andExpect(status().isNotFound());
 }
}
