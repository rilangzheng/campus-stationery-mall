package com.campus.stationery.order;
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
class SalesStatisticsTest {
 @Autowired MockMvc mvc;@Autowired JdbcTemplate jdbc;@Autowired ObjectMapper json;OrderLifecycleTest fixture;
 @BeforeEach void setup(){fixture=new OrderLifecycleTest();fixture.mvc=mvc;fixture.jdbc=jdbc;fixture.json=json;fixture.setup();}
 @Test void paidTimeBoundariesStatesSnapshotAndTieSorting() throws Exception {
  for(int i=0;i<4;i++){String id=fixture.create().get("id").asText();fixture.action(id,"mock-payment",200);jdbc.update("UPDATE orders SET paid_at=? WHERE id=?",i==0?"2026-10-10 00:00:00":i==3?"2026-10-11 00:00:00":"2026-10-10 23:59:59.999",id);
   if(i==1)jdbc.update("UPDATE orders SET status='SHIPPED',shipped_at=NOW(3) WHERE id=?",id);
   if(i==2){jdbc.update("UPDATE orders SET status='COMPLETED',shipped_at=NOW(3),completed_at=NOW(3),total_amount=50.00 WHERE id=?",id);jdbc.update("UPDATE order_item SET product_id=101,quantity=4,line_total=50.00 WHERE order_id=?",id);}
  }
  fixture.create();String cancelled=fixture.create().get("id").asText();fixture.action(cancelled,"cancel",200);jdbc.update("UPDATE product SET name='当前商品名称',price=99.99 WHERE id=105");
  var report=json.readTree(mvc.perform(get("/api/admin/statistics/sales?startDate=2026-10-10&endDate=2026-10-10").with(user("admin").roles("ADMIN"))).andExpect(status().isOk()).andReturn().getResponse().getContentAsString());assertEquals(3,report.get("paidOrderCount").asInt());assertEquals("100.00",report.get("salesAmount").asText());assertEquals("101",report.at("/productRanking/0/productId").asText());assertEquals("105",report.at("/productRanking/1/productId").asText());assertEquals(4,report.at("/productRanking/1/quantity").asInt());assertEquals("50.00",report.at("/productRanking/1/salesAmount").asText());assertEquals("当前商品名称",report.at("/productRanking/1/productName").asText());
 }
 @Test void emptyAndInvalidDatesOrPermissions() throws Exception {
  mvc.perform(get("/api/admin/statistics/sales?startDate=2099-01-01&endDate=2099-01-01").with(user("admin").roles("ADMIN"))).andExpect(status().isOk()).andExpect(jsonPath("$.paidOrderCount").value(0)).andExpect(jsonPath("$.salesAmount").value("0.00")).andExpect(jsonPath("$.productRanking").isEmpty());
  for(String q:new String[]{"","startDate=2026-10-10","startDate=2026-02-30&endDate=2026-03-01","startDate=2026-10-11&endDate=2026-10-10","startDate=2026-10-10&endDate=2026-10-10&userId=1"})mvc.perform(get("/api/admin/statistics/sales?"+q).with(user("admin").roles("ADMIN"))).andExpect(status().isBadRequest());mvc.perform(get("/api/admin/statistics/sales")).andExpect(status().isUnauthorized());mvc.perform(get("/api/admin/statistics/sales").with(user(fixture.owner))).andExpect(status().isForbidden());
 }
}
