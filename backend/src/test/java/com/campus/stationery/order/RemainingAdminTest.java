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
class RemainingAdminTest {
 @Autowired MockMvc mvc;@Autowired JdbcTemplate jdbc;@Autowired ObjectMapper json;OrderLifecycleTest fixture;
 @BeforeEach void setup(){fixture=new OrderLifecycleTest();fixture.mvc=mvc;fixture.jdbc=jdbc;fixture.json=json;fixture.setup();}
 @Test void unusedProductDeletesAllCartRowsAndReferencedProductIsProtected() throws Exception {
  jdbc.update("INSERT INTO product(category_id,name,specification,description,price,stock,status,created_at,updated_at) VALUES(2,'删除夹具','单件','',1.00,5,'ON_SALE',NOW(3),NOW(3))");long id=jdbc.queryForObject("SELECT id FROM product WHERE name='删除夹具'",Long.class);
  for(var u:new com.campus.stationery.auth.model.AppPrincipal[]{fixture.owner,fixture.other})jdbc.update("INSERT INTO cart_item(user_id,product_id,quantity,created_at,updated_at) VALUES(?,?,1,NOW(3),NOW(3))",u.id(),id);
  mvc.perform(delete("/api/admin/products/"+id).with(user("admin").roles("ADMIN")).with(csrf())).andExpect(status().isNoContent());assertEquals(0,jdbc.queryForObject("SELECT COUNT(*) FROM cart_item WHERE product_id=?",Integer.class,id));assertEquals(0,jdbc.queryForObject("SELECT COUNT(*) FROM product WHERE id=?",Integer.class,id));
  mvc.perform(delete("/api/admin/products/"+id).with(user("admin").roles("ADMIN")).with(csrf())).andExpect(status().isNotFound());
  fixture.create();mvc.perform(delete("/api/admin/products/105").with(user("admin").roles("ADMIN")).with(csrf())).andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("PRODUCT_IN_USE"));assertEquals(28,jdbc.queryForObject("SELECT stock FROM product WHERE id=105",Integer.class));
 }
 @Test void adminCancelsPendingExactlyOnceButCannotCancelPaid() throws Exception {
  String id=fixture.create().get("id").asText(),path="/api/admin/orders/"+id+"/cancel";
  String first=mvc.perform(post(path).with(user("admin").roles("ADMIN")).with(csrf()).contentType("application/json").content("{}")).andExpect(status().isOk()).andExpect(jsonPath("$.status").value("CANCELLED")).andExpect(jsonPath("$.customer.username").value("life_owner")).andReturn().getResponse().getContentAsString();
  assertEquals(json.readTree(first),json.readTree(mvc.perform(post(path).with(user("admin").roles("ADMIN")).with(csrf()).contentType("application/json").content("{}")).andExpect(status().isOk()).andReturn().getResponse().getContentAsString()));assertEquals(30,jdbc.queryForObject("SELECT stock FROM product WHERE id=105",Integer.class));
  String paid=fixture.create().get("id").asText();fixture.action(paid,"mock-payment",200);mvc.perform(post("/api/admin/orders/"+paid+"/cancel").with(user("admin").roles("ADMIN")).with(csrf()).contentType("application/json").content("{}")).andExpect(status().isConflict());
 }
 @Test void deletionAndAdminCancellationRequireRoleCsrfAndStrictPayload() throws Exception {
  mvc.perform(delete("/api/admin/products/105").with(user(fixture.owner)).with(csrf())).andExpect(status().isForbidden());mvc.perform(delete("/api/admin/products/105").with(user("admin").roles("ADMIN"))).andExpect(status().isForbidden());
  String id=fixture.create().get("id").asText(),path="/api/admin/orders/"+id+"/cancel";
  mvc.perform(post(path).with(user(fixture.owner)).with(csrf()).contentType("application/json").content("{}")).andExpect(status().isForbidden());mvc.perform(post(path).with(user("admin").roles("ADMIN")).contentType("application/json").content("{}")).andExpect(status().isForbidden());mvc.perform(post(path).with(user("admin").roles("ADMIN")).with(csrf()).contentType("application/json").content("{\"userId\":1}")).andExpect(status().isBadRequest());
 }
}
